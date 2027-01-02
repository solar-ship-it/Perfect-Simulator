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
import com.example.domain.calculators.DcCombinerSpdEngine
import com.example.domain.calculators.DcCombinerSpdInput
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

private const val DC_COMBINER_LAB_KEY = "dc_combiner_spd_lab"

@Composable
fun DcCombinerSpdLabPane(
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

    var nsText by rememberSaveable { mutableStateOf("18") }
    var npText by rememberSaveable { mutableStateOf("4") }
    var vocText by rememberSaveable { mutableStateOf("51.8") }
    var iscText by rememberSaveable { mutableStateOf("14.1") }
    var betaText by rememberSaveable { mutableStateOf("-0.25") }
    var minTempText by rememberSaveable { mutableStateOf("5") }
    var strRunText by rememberSaveable { mutableStateOf("18") }
    var mainRunText by rememberSaveable { mutableStateOf("25") }
    var maxVdText by rememberSaveable { mutableStateOf("2.0") }
    var isCopper by rememberSaveable { mutableStateOf(true) }
    var externalLps by rememberSaveable { mutableStateOf(false) }
    var soilRhoText by rememberSaveable { mutableStateOf("100") }
    var rodLenText by rememberSaveable { mutableStateOf("3.0") }
    var rodDiaText by rememberSaveable { mutableStateOf("16") }
    var targetEarthText by rememberSaveable { mutableStateOf("5.0") }
    var statusText by remember { mutableStateOf("") }
    var handoffBanner by remember { mutableStateOf("") }
    var prefilledArrayKw by remember { mutableStateOf<String?>(null) }
    var prefilledPanelWatts by remember { mutableStateOf("585") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val kw = initialPrefill["arrayKw"]?.toDoubleOrNull()
            val wp = initialPrefill["panelWatts"]?.toDoubleOrNull() ?: 585.0
            val modCnt = initialPrefill["moduleCount"]?.toIntOrNull() ?: 0
            if (kw != null) prefilledArrayKw = dcFmt(kw, 1)
            prefilledPanelWatts = dcFmt(wp, 0)

            val missingStrings = initialPrefill["ns"].isNullOrBlank() || initialPrefill["np"].isNullOrBlank()
            if (kw != null && missingStrings) {
                val plan = com.example.domain.reference.SolarEquipmentCatalog.recommendStringAndInverterForArray(
                    targetKwp = kw,
                    panelWatts = wp,
                    moduleCount = modCnt
                )
                nsText = plan.nsPerString.toString()
                npText = plan.totalStrings.toString()
                vocText = dcFmt(plan.panel.vocV, 1)
                iscText = dcFmt(plan.panel.iscA, 1)
                betaText = dcFmt(plan.panel.tempCoeffVocPctPerC, 2)
            }

            (initialPrefill["voc"] ?: initialPrefill["modVoc"])?.takeIf { it.isNotBlank() }?.let { vocText = it }
            (initialPrefill["isc"] ?: initialPrefill["modIsc"])?.takeIf { it.isNotBlank() }?.let { iscText = it }
            initialPrefill["ns"]?.takeIf { it.isNotBlank() }?.let { nsText = it }
            (initialPrefill["npTotal"] ?: initialPrefill["np"])?.takeIf { it.isNotBlank() }?.let { npText = it }
            initialPrefill["betaVoc"]?.takeIf { it.isNotBlank() }?.let { betaText = it }
            initialPrefill["minTemp"]?.takeIf { it.isNotBlank() }?.let { minTempText = it }
            val src = initialPrefill["source"]?.takeIf { it.isNotBlank() }
                ?: initialPrefill["jobCode"]?.takeIf { it.isNotBlank() }
                ?: "RCC / Job Handoff"
            handoffBanner = buildString {
                append("Auto-filled from $src: ")
                kw?.let { append("${dcFmt(it, 1)} kWp · ") }
                append("${nsText}S × ${npText}P strings")
            }
        }
    }

    val result = remember(
        nsText, npText, vocText, iscText, betaText, minTempText,
        strRunText, mainRunText, maxVdText, isCopper, externalLps,
        soilRhoText, rodLenText, rodDiaText, targetEarthText
    ) {
        DcCombinerSpdEngine.calculate(
            DcCombinerSpdInput(
                modulesPerString = nsText.toIntOrNull() ?: 18,
                parallelStrings = npText.toIntOrNull() ?: 4,
                panelVocV = vocText.toDoubleOrNull() ?: 51.8,
                panelIscA = iscText.toDoubleOrNull() ?: 14.1,
                betaVocPctPerC = betaText.toDoubleOrNull() ?: -0.25,
                minTempC = minTempText.toDoubleOrNull() ?: 5.0,
                stringRunM = strRunText.toDoubleOrNull() ?: 18.0,
                mainRunM = mainRunText.toDoubleOrNull() ?: 25.0,
                isCopper = isCopper,
                maxVdropPct = maxVdText.toDoubleOrNull() ?: 2.0,
                externalLpsPresent = externalLps,
                soilResistivityOhmM = soilRhoText.toDoubleOrNull() ?: 100.0,
                rodLengthM = rodLenText.toDoubleOrNull() ?: 3.0,
                rodDiameterMm = rodDiaText.toDoubleOrNull() ?: 16.0,
                targetEarthOhm = targetEarthText.toDoubleOrNull() ?: 5.0
            )
        )
    }

    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == DC_COMBINER_LAB_KEY } }

    LaunchedEffect(result) {
        onReportSnapshot(
            listOf(
                "Cold String Voc" to "${dcFmt(result.vocColdStringV, 0)} V (${result.dcBusClassV}V class)",
                "gPV String Fuse" to "${result.gpvFuseRatingA} A (min ${dcFmt(result.gpvFuseMinA, 1)} A)",
                "DC Isolator / MCCB" to "${result.dcIsolatorRatingA} A (${result.dcBusClassV} VDC)",
                "String / Main Cable" to "${dcFmt(result.stringCableMm2, 1)} / ${dcFmt(result.mainCableMm2, 0)} mm²",
                "DC SPD" to "${result.dcSpdType}, Uc=${result.dcSpdUcV}V, Imax=${result.dcSpdImaxKa}kA",
                "Earth Pits" to "${result.recommendedEarthPits} pit(s) ≈ ${dcFmt(result.combinedEarthOhm, 2)} Ω"
            ),
            "Ifuse ≥ 1.56×Isc | Iiso ≥ 1.25×Np×Isc | R_rod = ρ/(2πL)·(ln(4L/d)−1)"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 20.dp)
            .testTag("dc_combiner_spd_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (handoffBanner.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cs.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("dc_comb_handoff_banner")
            ) {
                Text(
                    handoffBanner,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                )
            }
        }

        // Quick options
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = isCopper,
                onClick = { isCopper = true },
                label = { Text("Copper (Cu)", maxLines = 1) },
                modifier = Modifier.testTag("dc_comb_cu_chip")
            )
            FilterChip(
                selected = !isCopper,
                onClick = { isCopper = false },
                label = { Text("Aluminium (Al)", maxLines = 1) },
                modifier = Modifier.testTag("dc_comb_al_chip")
            )
            FilterChip(
                selected = externalLps,
                onClick = { externalLps = !externalLps },
                label = { Text("External LPS (T1+T2)", maxLines = 1) },
                modifier = Modifier.testTag("dc_comb_lps_chip")
            )
        }

        if (labPresets.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                labPresets.forEach { p ->
                    InputChip(
                        selected = false,
                        onClick = {
                            val parts = p.data.split("|")
                            if (parts.size >= 5) {
                                nsText = parts[1]; npText = parts[2]; vocText = parts[3]; iscText = parts[4]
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

        // KPI Hero Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().testTag("dc_comb_summary_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Combiner & Protection Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "${result.dcBusClassV} V DC Bus",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = cs.primary
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DcMetric("gPV Fuse", "${result.gpvFuseRatingA} A", "min ${dcFmt(result.gpvFuseMinA, 1)} A", Modifier.weight(1f))
                    DcMetric("DC Isolator", "${result.dcIsolatorRatingA} A", "Isc ${dcFmt(result.totalIscA, 1)} A", Modifier.weight(1f))
                    DcMetric("Earth Pits", "${result.recommendedEarthPits}x", "≈ ${dcFmt(result.combinedEarthOhm, 1)} Ω", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DcMetric("String Cable", "${dcFmt(result.stringCableMm2, 1)} mm²", "ΔV ${dcFmt(result.stringVdropPct, 2)}%", Modifier.weight(1f))
                    DcMetric("Main DC Cable", "${dcFmt(result.mainCableMm2, 0)} mm²", "ΔV ${dcFmt(result.mainVdropPct, 2)}%", Modifier.weight(1f))
                    DcMetric("PE Bonding", "${dcFmt(result.peConductorMm2, 0)} mm²", "Cu eq.", Modifier.weight(1f))
                }
            }
        }

        // Warnings
        if (result.warnings.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = lab.warningColor.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("dc_comb_warnings_card")
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Warning", tint = lab.warningColor, modifier = Modifier.size(16.dp))
                        Text("Compliance Checks", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = lab.warningColor)
                    }
                    result.warnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.labelSmall, color = cs.onSurface)
                    }
                }
            }
        }

        // SPD Selection Card
        DcCard("SPD & Surge Coordination (IEC 61643)") {
            DcKvRow("Cold String Voc (${minTempText}°C)", "${dcFmt(result.vocColdStringV, 1)} V")
            DcKvRow("STC String Voc (25°C)", "${dcFmt(result.vocStcStringV, 1)} V")
            HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.6f))
            DcKvRow("DC SPD Class", result.dcSpdType)
            DcKvRow("DC SPD Uc / Imax / Up", "${result.dcSpdUcV} V / ${result.dcSpdImaxKa} kA / ≤${dcFmt(result.dcSpdUpKv, 1)} kV")
            DcKvRow("AC SPD Class", "${result.acSpdType} (Uc ${result.acSpdUcV} V)")
            DcKvRow("Single Earth Rod R", "${dcFmt(result.singleRodOhm, 2)} Ω (Dwight)")
        }

        // Action Buttons
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val estKw = prefilledArrayKw?.toDoubleOrNull()
                        ?: (((nsText.toIntOrNull() ?: 18) * (npText.toIntOrNull() ?: 4) * (vocText.toDoubleOrNull() ?: 51.8) * (iscText.toDoubleOrNull() ?: 14.1) * 0.78) / 1000.0)
                    onHandoffToLab(
                        "solar_boq_lab",
                        mapOf(
                            "arrayKw" to dcFmt(estKw.coerceAtLeast(1.0), 1),
                            "panelWatts" to prefilledPanelWatts
                        )
                    )
                },
                modifier = Modifier.weight(1.3f).minimumInteractiveComponentSize().testTag("dc_comb_handoff_boq_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Proposal BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            FilledTonalButton(
                onClick = {
                    val estKw = prefilledArrayKw?.toDoubleOrNull()
                        ?: (((nsText.toIntOrNull() ?: 18) * (npText.toIntOrNull() ?: 4) * (vocText.toDoubleOrNull() ?: 51.8) * (iscText.toDoubleOrNull() ?: 14.1) * 0.78) / 1000.0)
                    onHandoffToLab(
                        "solar_boq_tender_lab",
                        mapOf(
                            "arrayKw" to dcFmt(estKw.coerceAtLeast(1.0), 1),
                            "panelWatts" to prefilledPanelWatts
                        )
                    )
                },
                modifier = Modifier.weight(1.1f).minimumInteractiveComponentSize().testTag("dc_comb_handoff_tender_btn")
            ) {
                Text("Tender BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    onHandoffToLab(
                        "mppt_lab",
                        mapOf(
                            "source" to "DC Combiner",
                            "ns" to nsText,
                            "np" to npText,
                            "modVoc" to vocText,
                            "modIsc" to iscText,
                            "betaVoc" to betaText
                        )
                    )
                },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("dc_comb_handoff_mppt_btn")
            ) { Text("MPPT Strings", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            OutlinedButton(
                onClick = {
                    val summaryTxt = buildString {
                        appendLine("DC Combiner, SPD & Earthing Summary (${nsText}S×${npText}P)")
                        appendLine("Cold Voc: ${dcFmt(result.vocColdStringV, 1)} V -> ${result.dcBusClassV}V Bus")
                        appendLine("gPV Fuse: ${result.gpvFuseRatingA} A | DC Isolator: ${result.dcIsolatorRatingA} A")
                        appendLine("String Cable: ${dcFmt(result.stringCableMm2, 1)} mm² (${dcFmt(result.stringVdropPct, 2)}%)")
                        appendLine("Main DC Cable: ${dcFmt(result.mainCableMm2, 0)} mm² (${dcFmt(result.mainVdropPct, 2)}%) | PE: ${dcFmt(result.peConductorMm2, 0)} mm²")
                        appendLine("DC SPD: ${result.dcSpdType} Uc=${result.dcSpdUcV}V Imax=${result.dcSpdImaxKa}kA")
                        appendLine("AC SPD: ${result.acSpdType} Uc=${result.acSpdUcV}V")
                        appendLine("Earth Pits: ${result.recommendedEarthPits}x (${dcFmt(result.combinedEarthOhm, 2)} Ω)")
                    }
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                        ?.setPrimaryClip(ClipData.newPlainText("DC Combiner Summary", summaryTxt))
                    statusText = "Summary copied to clipboard."
                },
                modifier = Modifier.weight(1f).testTag("dc_comb_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", maxLines = 1)
            }
            IconButton(onClick = { showSave = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("dc_comb_save_preset_btn")) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save combiner preset")
            }
        }
        if (statusText.isNotBlank()) {
            Text(statusText, style = MaterialTheme.typography.labelSmall, color = cs.primary)
        }

        // Inputs: String & Fuse
        DcCard("PV Array & String Parameters") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DcNum("Modules/Str", nsText, { nsText = it }, Modifier.weight(1f))
                DcNum("Strings (Np)", npText, { npText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DcNum("Voc (V)", vocText, { vocText = it }, Modifier.weight(1f))
                DcNum("Isc (A)", iscText, { iscText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DcNum("β Voc (%/°C)", betaText, { betaText = it }, Modifier.weight(1f))
                DcNum("Min Temp (°C)", minTempText, { minTempText = it }, Modifier.weight(1f))
            }
        }

        // Inputs: Cable runs & Earthing
        DcCard("DC Cable Runs & Earthing Soil") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DcNum("Str Run (m)", strRunText, { strRunText = it }, Modifier.weight(1f))
                DcNum("Main Run (m)", mainRunText, { mainRunText = it }, Modifier.weight(1f))
                DcNum("Max ΔV (%)", maxVdText, { maxVdText = it }, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DcNum("Soil ρ (Ω·m)", soilRhoText, { soilRhoText = it }, Modifier.weight(1f))
                DcNum("Rod L (m)", rodLenText, { rodLenText = it }, Modifier.weight(1f))
                DcNum("Target R (Ω)", targetEarthText, { targetEarthText = it }, Modifier.weight(1f))
            }
            DcNum("Rod Diameter (mm)", rodDiaText, { rodDiaText = it }, Modifier.fillMaxWidth())
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save DC Combiner Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${nsText}S×${npText}P ${result.dcBusClassV}V" }
                onSavePreset(
                    DC_COMBINER_LAB_KEY,
                    lbl,
                    "Fuse ${result.gpvFuseRatingA}A · Iso ${result.dcIsolatorRatingA}A · ${result.recommendedEarthPits} pits",
                    "DC|$nsText|$npText|$vocText|$iscText"
                )
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun DcCard(title: String, content: @Composable ColumnScope.() -> Unit) {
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
private fun DcMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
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
private fun DcNum(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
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
private fun DcKvRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
}

private fun dcFmt(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)
