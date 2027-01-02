package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.*
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val BESS_LAB_KEY = "bess_lab"

@Composable
fun BessCalculatorPane(
    onOpenBessTemplate: (CircuitProject) -> Unit = {},
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == BESS_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var enclosureType by remember { mutableStateOf(BessEnclosureType.CONTAINER_40FT) }
    var loadKwText by remember { mutableStateOf("1000") }
    var hoursText by remember { mutableStateOf("3.0") }
    var dodText by remember { mutableStateOf("90") }
    var rteText by remember { mutableStateOf("88") }
    var dcVText by remember { mutableStateOf("1500") }
    var acVText by remember { mutableStateOf("400") }
    var mvKvText by remember { mutableStateOf("11") }
    var pvKwpText by remember { mutableStateOf("1200") }
    var pshText by remember { mutableStateOf("5.0") }
    var cellAhText by remember { mutableStateOf("280") }
    var zPctText by remember { mutableStateOf("5.0") }

    fun applyPreset(preset: BessPreset) {
        val p = preset.input
        enclosureType = p.enclosureType
        loadKwText = p.targetLoadKw.toInt().toString()
        hoursText = p.backupHours.toString()
        dodText = p.dodPercent.toInt().toString()
        rteText = p.roundTripEffPercent.toInt().toString()
        dcVText = p.dcBusVoltage.toInt().toString()
        acVText = p.acLowVoltageV.toInt().toString()
        mvKvText = p.mvGridVoltageKv.toInt().toString()
        pvKwpText = p.pvArrayKwp.toInt().toString()
        pshText = p.peakSunHours.toString()
    }

    val input = remember(
        enclosureType, loadKwText, hoursText, dodText, rteText,
        dcVText, acVText, mvKvText, pvKwpText, pshText, cellAhText, zPctText
    ) {
        BessSizingInput(
            enclosureType = enclosureType,
            targetLoadKw = loadKwText.toDoubleOrNull() ?: 1000.0,
            backupHours = hoursText.toDoubleOrNull() ?: 3.0,
            dodPercent = dodText.toDoubleOrNull() ?: 90.0,
            roundTripEffPercent = rteText.toDoubleOrNull() ?: 88.0,
            dcBusVoltage = dcVText.toDoubleOrNull() ?: enclosureType.defaultDcV,
            acLowVoltageV = acVText.toDoubleOrNull() ?: 400.0,
            mvGridVoltageKv = mvKvText.toDoubleOrNull() ?: 11.0,
            pvArrayKwp = pvKwpText.toDoubleOrNull() ?: 1200.0,
            peakSunHours = pshText.toDoubleOrNull() ?: 5.0,
            cellCapacityAh = cellAhText.toDoubleOrNull() ?: 280.0,
            transformerZPercent = zPctText.toDoubleOrNull() ?: 5.0
        )
    }

    val result = remember(input) { BessCalculatorEngine.calculate(input) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Quick BESS System Presets
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth().testTag("bess_summary_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "BESS System Architecture & Sizing",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                enclosureType.summary,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    saveName = "BESS ${loadKwText}kW ${hoursText}h"
                                    showSaveDialog = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("bess_save_preset_btn")
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom BESS preset", tint = MaterialTheme.colorScheme.primary)
                            }
                            CopyIconButton(
                                textToCopy = "BESS (${enclosureType.label}): ${loadKwText}kW × ${hoursText}h, Installed=${String.format("%.1f", result.actualInstalledKwh)} kWh (${result.enclosureCount} units), PCS=${result.pcsRatedKva.toInt()} kVA, Xfmr=${result.recommendedTransformerKva} kVA, PV=${pvKwpText} kWp, Gen=${result.recommendedGeneratorKva} kVA",
                                contentDescription = "Copy BESS sizing summary",
                                testTag = "copy_bess_result_btn"
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BessCalculatorEngine.presets.forEach { preset ->
                            FilterChip(
                                selected = enclosureType == preset.input.enclosureType &&
                                    (loadKwText.toDoubleOrNull() ?: 0.0) == preset.input.targetLoadKw,
                                onClick = { applyPreset(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("bess_preset_${preset.id}")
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
                                        if (parts.size >= 12) {
                                            enclosureType = BessEnclosureType.entries.firstOrNull { it.name == parts[0] } ?: BessEnclosureType.CONTAINER_40FT
                                            loadKwText = parts[1]; hoursText = parts[2]; dodText = parts[3]
                                            rteText = parts[4]; dcVText = parts[5]; acVText = parts[6]
                                            mvKvText = parts[7]; pvKwpText = parts[8]; pshText = parts[9]
                                            cellAhText = parts[10]; zPctText = parts[11]
                                        }
                                    },
                                    onDelete = { onDeletePreset(preset.id) }
                                )
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BessEnclosureType.entries.forEach { enc ->
                            FilterChip(
                                selected = enclosureType == enc,
                                onClick = {
                                    enclosureType = enc
                                    dcVText = enc.defaultDcV.toInt().toString()
                                },
                                label = { Text(enc.label) },
                                modifier = Modifier.testTag("bess_enc_${enc.name.lowercase()}")
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessKpiBox(
                            label = "Installed BESS",
                            value = if (result.actualInstalledKwh >= 1000.0) {
                                "${String.format("%.2f", result.actualInstalledKwh / 1000.0)} MWh"
                            } else {
                                "${result.actualInstalledKwh.toInt()} kWh"
                            },
                            sub = "${result.enclosureCount}× ${if (enclosureType == BessEnclosureType.CABINET_SYSTEM) "Cabinets" else "Containers"}",
                            color = labColors.voltagePositive,
                            modifier = Modifier.weight(1f)
                        )
                        BessKpiBox(
                            label = "PCS & Transformer",
                            value = "${result.pcsRatedKva.toInt()} kVA",
                            sub = "Xfmr ${result.recommendedTransformerKva} kVA (${input.acLowVoltageV.toInt()}V/${input.mvGridVoltageKv.toInt()}kV)",
                            color = labColors.currentFlow,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessKpiBox(
                            label = "PV + PV Inverter",
                            value = "${result.pvRecommendedInverterKw.toInt()} kW",
                            sub = "${String.format("%.0f", result.pvDailyEnergyKwh)} kWh/d (${String.format("%.0f", result.pvCoveragePercent)}% BESS)",
                            color = Color(0xFFFACC15),
                            modifier = Modifier.weight(1f)
                        )
                        BessKpiBox(
                            label = "Backup Generator",
                            value = "${result.recommendedGeneratorKva} kVA",
                            sub = "~${String.format("%.1f", result.genFuelBurnLph)} L/hr • ${String.format("%.1f", result.cRate)}C",
                            color = labColors.traceChannels[2],
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Direct Circuit Template Launchers
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenBessTemplate(CircuitTemplates.bessContainerUtilitySystem()) },
                            modifier = Modifier.weight(1f).testTag("open_bess_container_tpl_btn")
                        ) {
                            Icon(Icons.Default.DeveloperBoard, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Container Circuit", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { onOpenBessTemplate(CircuitTemplates.bessCabinetCommercialSystem()) },
                            modifier = Modifier.weight(1f).testTag("open_bess_cabinet_tpl_btn")
                        ) {
                            Icon(Icons.Default.ViewModule, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cabinet Circuit", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Live Single-Line Architecture Block Diagram
        item {
            Card(modifier = Modifier.fillMaxWidth().testTag("bess_architecture_diagram_card")) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "BESS Single-Line Diagram (PV + Battery Bank + PCS + Generator + Step-Up Transformer)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    BessBlockDiagramCanvas(
                        enclosureType = enclosureType,
                        result = result,
                        input = input,
                        modifier = Modifier.fillMaxWidth().height(195.dp)
                    )
                }
            }
        }

        // Design Parameters Card
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("Target Load (kW)", loadKwText, { loadKwText = it }, Modifier.weight(1f), "bess_load_input")
                        BessNumField("Backup (hrs)", hoursText, { hoursText = it }, Modifier.weight(1f), "bess_hours_input")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("DoD (%)", dodText, { dodText = it }, Modifier.weight(1f), "bess_dod_input")
                        BessNumField("Round-Trip Eff (%)", rteText, { rteText = it }, Modifier.weight(1f), "bess_rte_input")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("DC Bus (V)", dcVText, { dcVText = it }, Modifier.weight(1f), "bess_dcv_input")
                        BessNumField("Cell Capacity (Ah)", cellAhText, { cellAhText = it }, Modifier.weight(1f), "bess_cellah_input")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("LV AC Bus (V)", acVText, { acVText = it }, Modifier.weight(1f), "bess_acv_input")
                        BessNumField("MV Grid (kV)", mvKvText, { mvKvText = it }, Modifier.weight(1f), "bess_mvkv_input")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("PV Array (kWp)", pvKwpText, { pvKwpText = it }, Modifier.weight(1f), "bess_pv_input")
                        BessNumField("Peak Sun Hrs (h/d)", pshText, { pshText = it }, Modifier.weight(1f), "bess_psh_input")
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BessNumField("Xfmr %Z (%)", zPctText, { zPctText = it }, Modifier.weight(1f), "bess_zpct_input")
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Detailed Engineering Specifications Breakdown
        item {
            Card(modifier = Modifier.fillMaxWidth().testTag("bess_engineering_report_card")) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Detailed Subsystem Engineering Report",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    HorizontalDivider()
                    val specs = listOf(
                        "Usable / Gross Battery Energy" to "${String.format("%.1f", result.usableEnergyKwh)} / ${String.format("%.1f", result.grossRequiredKwh)} kWh",
                        "Enclosure Units" to "${result.enclosureCount}× ${enclosureType.label} (${String.format("%.1f", result.estimatedWeightTons)} t)",
                        "Battery Bank Matrix (LFP 3.2V)" to "${result.cellsInSeries}S × ${result.parallelStrings}P (${String.format("%.1f", result.actualDcVoltage)} VDC, ${result.totalBankAh.toInt()} Ah)",
                        "Max DC Current & C-Rate" to "${String.format("%.1f", result.maxDcCurrentA)} A  •  ${String.format("%.2f", result.cRate)} C",
                        "PCS Bidirectional Inverter" to "${String.format("%.1f", result.pcsRatedKva)} kVA  •  ${String.format("%.1f", result.pcsAcCurrentA)} A @ ${input.acLowVoltageV.toInt()}V",
                        "Step-Up Transformer" to "${result.recommendedTransformerKva} kVA  •  LV ${String.format("%.1f", result.xfmrLvCurrentA)}A / HV ${String.format("%.1f", result.xfmrHvCurrentA)}A",
                        "LV Bus Short-Circuit (Isc)" to "${String.format("%.2f", result.xfmrLvFaultKa)} kA @ ${input.transformerZPercent}% Z",
                        "PV Array & String Inverter" to "${input.pvArrayKwp.toInt()} kWp → ${String.format("%.1f", result.pvRecommendedInverterKw)} kW Inv (${String.format("%.1f", result.pvInverterAcCurrentA)} A)",
                        "Backup Diesel/Gas Generator" to "${result.recommendedGeneratorKva} kVA  •  ~${String.format("%.1f", result.genFuelBurnLph)} L/hr fuel",
                        "Aux HVAC / Fire / BMS Load" to "${String.format("%.1f", result.auxHvacLoadKw)} kW continuous parasitic"
                    )
                    specs.forEachIndexed { idx, (label, value) ->
                        BessSpecRow(label = label, value = value)
                        if (idx < specs.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save BESS Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "BESS ${loadKwText}kW" }
                val summary = "${loadKwText}kW • ${result.pcsRatedKva.toInt()} kVA PCS"
                onSavePreset(
                    BESS_LAB_KEY,
                    label,
                    summary,
                    "${enclosureType.name}|$loadKwText|$hoursText|$dodText|$rteText|$dcVText|$acVText|$mvKvText|$pvKwpText|$pshText|$cellAhText|$zPctText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun BessBlockDiagramCanvas(
    enclosureType: BessEnclosureType,
    result: BessSizingResult,
    input: BessSizingInput,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val textMeasurer = rememberTextMeasurer()
    val primaryColor = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val cardBg = MaterialTheme.colorScheme.surfaceVariant

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val boxStroke = Stroke(width = 2.5f)

        fun drawBlock(xFrac: Float, yFrac: Float, bwFrac: Float, bhFrac: Float, border: Color, title: String, sub: String) {
            val bx = w * xFrac
            val by = h * yFrac
            val bw = w * bwFrac
            val bh = h * bhFrac
            drawRoundRect(
                color = cardBg,
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(10f, 10f)
            )
            drawRoundRect(
                color = border,
                topLeft = Offset(bx, by),
                size = Size(bw, bh),
                cornerRadius = CornerRadius(10f, 10f),
                style = boxStroke
            )
            val tLayout = textMeasurer.measure(
                title,
                TextStyle(color = onSurface, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            )
            val sLayout = textMeasurer.measure(
                sub,
                TextStyle(color = border, fontSize = 10.sp, fontFamily = JetBrainsMonoFontFamily)
            )
            drawText(tLayout, topLeft = Offset(bx + (bw - tLayout.size.width) / 2f, by + bh * 0.20f))
            drawText(sLayout, topLeft = Offset(bx + (bw - sLayout.size.width) / 2f, by + bh * 0.56f))
        }

        // AC Common Busbar vertical spine at x = 0.54w
        val busX = w * 0.54f
        drawLine(labColors.voltagePositive, Offset(busX, h * 0.08f), Offset(busX, h * 0.92f), strokeWidth = 6f)

        // Connections
        // BESS -> PCS -> AC Bus
        drawLine(labColors.currentFlow, Offset(w * 0.25f, h * 0.20f), Offset(w * 0.29f, h * 0.20f), 3f)
        drawLine(labColors.voltagePositive, Offset(w * 0.49f, h * 0.20f), Offset(busX, h * 0.20f), 3f)
        // PV -> PV Inv -> AC Bus
        drawLine(Color(0xFFFACC15), Offset(w * 0.25f, h * 0.52f), Offset(w * 0.29f, h * 0.52f), 3f)
        drawLine(labColors.voltagePositive, Offset(w * 0.49f, h * 0.52f), Offset(busX, h * 0.52f), 3f)
        // Generator -> AC Bus
        drawLine(labColors.traceChannels[2], Offset(w * 0.49f, h * 0.83f), Offset(busX, h * 0.83f), 3f)
        // AC Bus -> Transformer -> Grid
        drawLine(labColors.voltagePositive, Offset(busX, h * 0.50f), Offset(w * 0.60f, h * 0.50f), 3f)
        drawLine(primaryColor, Offset(w * 0.80f, h * 0.50f), Offset(w * 0.84f, h * 0.50f), 3f)

        // Row 1: BESS Enclosure -> PCS
        val encTag = if (enclosureType == BessEnclosureType.CABINET_SYSTEM) "${result.enclosureCount}× CAB" else "${result.enclosureCount}× CONT"
        drawBlock(0.02f, 0.06f, 0.23f, 0.28f, labColors.currentFlow, "BESS $encTag", "${result.actualDcVoltage.toInt()}V ${result.actualInstalledKwh.toInt()}kWh")
        drawBlock(0.29f, 0.06f, 0.20f, 0.28f, labColors.voltagePositive, "PCS", "${result.pcsRatedKva.toInt()} kVA")

        // Row 2: PV Array -> PV Inverter
        drawBlock(0.02f, 0.38f, 0.23f, 0.28f, Color(0xFFFACC15), "PV ARRAY", "${input.pvArrayKwp.toInt()} kWp")
        drawBlock(0.29f, 0.38f, 0.20f, 0.28f, Color(0xFFFACC15), "PV INV", "${result.pvRecommendedInverterKw.toInt()} kW")

        // Row 3: Backup Generator
        drawBlock(0.29f, 0.70f, 0.20f, 0.26f, labColors.traceChannels[2], "GENERATOR", "${result.recommendedGeneratorKva} kVA")

        // Right: Step-Up Transformer -> MV Grid/Load
        drawBlock(0.60f, 0.34f, 0.20f, 0.32f, primaryColor, "XFMR", "${result.recommendedTransformerKva} kVA")
        drawBlock(0.84f, 0.34f, 0.14f, 0.32f, labColors.voltagePositive, "GRID", "${input.mvGridVoltageKv.toInt()} kV")
    }
}

@Composable
private fun BessKpiBox(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BessNumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    tag: String
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag(tag)
    )
}

@Composable
private fun BessSpecRow(label: String, value: String) {
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        if (maxWidth >= 480.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.45f)
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.55f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
