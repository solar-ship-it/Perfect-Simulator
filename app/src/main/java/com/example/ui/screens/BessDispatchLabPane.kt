package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.BessDispatchPdfExporter
import com.example.data.storage.BessDispatchReportMeta
import com.example.data.storage.ClientJobStore
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

private data class TouTariffPreset(
    val id: String,
    val label: String,
    val offPeak: Double,
    val peak: Double,
    val export: Double,
    val demandCharge: Double
)

private val BESS_TOU_PRESETS = listOf(
    TouTariffPreset("bd_ht_ind", "BD HT Industrial", 8.5, 14.5, 7.0, 70.0),
    TouTariffPreset("bd_lt_com", "Commercial LT", 10.2, 16.0, 8.0, 60.0),
    TouTariffPreset("net_meter_peak", "Peak Arbitrage", 7.8, 17.5, 6.5, 95.0)
)

@Composable
fun BessDispatchLabPane(
    currency: AppCurrency = AppCurrency.BDT,
    savedPresets: List<com.example.data.settings.SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    initialPrefill: Map<String, String> = emptyMap(),
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }

    var peakLoadText by remember { mutableStateOf("500.0") }
    var solarKwpText by remember { mutableStateOf("400.0") }
    var battCapText by remember { mutableStateOf("800.0") }
    var pcsKwText by remember { mutableStateOf("250.0") }
    var limitKwText by remember { mutableStateOf("350.0") }
    var tariffOffPeakText by remember { mutableStateOf("8.5") }
    var tariffPeakText by remember { mutableStateOf("14.5") }
    var exportTariffText by remember { mutableStateOf("7.0") }
    var demandChargeText by remember { mutableStateOf("70.0") }
    var selectedTariffId by remember { mutableStateOf("bd_ht_ind") }

    var showSave by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("Factory Peak Shaving BESS") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    fun applySolarToBess(kw: Double, label: String) {
        if (kw <= 0.0) return
        solarKwpText = String.format(Locale.US, "%.1f", kw)
        val estLoad = (kw * 1.25).coerceAtLeast(50.0)
        peakLoadText = String.format(Locale.US, "%.0f", estLoad)
        battCapText = String.format(Locale.US, "%.0f", (kw * 2.0).coerceAtLeast(100.0))
        pcsKwText = String.format(Locale.US, "%.0f", (kw * 0.65).coerceAtLeast(25.0))
        limitKwText = String.format(Locale.US, "%.0f", (estLoad * 0.70).coerceAtLeast(50.0))
        statusMsg = "Loaded ${String.format(Locale.US, "%.1f", kw)} kWp sizing from $label."
    }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isEmpty()) return@LaunchedEffect
        val solarVal = (initialPrefill["solarKwp"] ?: initialPrefill["arrayKw"])?.toDoubleOrNull()
        val peakVal = initialPrefill["peakLoadKw"]?.toDoubleOrNull()
        if (solarVal != null && solarVal > 0.0) {
            applySolarToBess(solarVal, initialPrefill["source"] ?: initialPrefill["jobCode"] ?: "Handoff")
        }
        if (peakVal != null && peakVal > 0.0) {
            peakLoadText = String.format(Locale.US, "%.0f", peakVal)
        }
        initialPrefill["batteryKwh"]?.toDoubleOrNull()?.takeIf { it > 0.0 }?.let {
            battCapText = String.format(Locale.US, "%.0f", it)
        }
    }

    val input = remember(
        peakLoadText,
        solarKwpText,
        battCapText,
        pcsKwText,
        limitKwText,
        tariffOffPeakText,
        tariffPeakText,
        exportTariffText,
        demandChargeText
    ) {
        BessDispatchInput(
            peakLoadKw = peakLoadText.toDoubleOrNull() ?: 500.0,
            solarKwp = solarKwpText.toDoubleOrNull() ?: 400.0,
            batteryCapacityKwh = battCapText.toDoubleOrNull() ?: 800.0,
            maxPcsKw = pcsKwText.toDoubleOrNull() ?: 250.0,
            peakShavingLimitKw = limitKwText.toDoubleOrNull() ?: 350.0,
            gridTariffOffPeakBdt = tariffOffPeakText.toDoubleOrNull() ?: 8.5,
            gridTariffPeakBdt = tariffPeakText.toDoubleOrNull() ?: 14.5,
            exportTariffBdt = exportTariffText.toDoubleOrNull() ?: 7.0,
            demandChargePerKwBdt = demandChargeText.toDoubleOrNull() ?: 70.0
        )
    }

    val result = remember(input) { BessDispatchEngine.simulate(input) }

    val reportMeta = remember(activeJob, selectedTariffId) {
        val job = activeJob
        val tariffLabel = BESS_TOU_PRESETS.firstOrNull { it.id == selectedTariffId }?.label ?: "Custom TOU Tariff"
        BessDispatchReportMeta(
            jobCode = job?.jobCode ?: "BESS-2026-01",
            clientName = job?.clientName ?: "Industrial Microgrid Client",
            siteLocation = job?.siteLocation ?: "Dhaka, Bangladesh",
            contactEmail = job?.contactEmail.orEmpty(),
            utilityTariffName = tariffLabel
        )
    }

    LaunchedEffect(result, currency) {
        onReportSnapshot(
            listOf(
                "Peak Load / Solar" to "${String.format(Locale.US, "%.0f", input.peakLoadKw)} kW / ${String.format(Locale.US, "%.0f", input.solarKwp)} kWp",
                "BESS / PCS" to "${String.format(Locale.US, "%.0f", input.batteryCapacityKwh)} kWh / ${String.format(Locale.US, "%.0f", input.maxPcsKw)} kW",
                "Peak Before -> After" to "${String.format(Locale.US, "%.1f", result.maxGridDemandBeforeKw)} -> ${String.format(Locale.US, "%.1f", result.maxGridDemandAfterKw)} kW",
                "TOU Tariff (Off/Peak)" to "${tariffOffPeakText} / ${tariffPeakText} ${currency.code}/kWh",
                "Monthly / Annual Savings" to "${String.format(Locale.US, "%,.0f", result.monthlySavingsBdt)} / ${String.format(Locale.US, "%,.0f", result.annualSavingsBdt)} ${currency.code}",
                "Simple Payback" to "${String.format(Locale.US, "%.1f", result.simplePaybackYears)} yrs"
            ),
            "Bill Savings = ΔPeak·DemandRate + ShavedEnergy·(Peak - OffPeak)"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("bess_dispatch_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = labColors.voltagePositive)
                    Column {
                        Text(
                            "BESS Peak Shaving & TOU Tariff",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "24h Microgrid Dispatch, Tariff Savings & PDF Report",
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = { showSave = true }, modifier = Modifier.minimumInteractiveComponentSize().testTag("bess_dispatch_save_preset_btn")) {
                    Icon(Icons.Default.BookmarkBorder, contentDescription = "Save Preset", tint = cs.primary)
                }
            }
        }

        // Inputs Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Microgrid & Battery Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = peakLoadText,
                        onValueChange = { peakLoadText = it },
                        label = { Text("Peak Load (kW)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_peak_load_input")
                    )
                    OutlinedTextField(
                        value = solarKwpText,
                        onValueChange = { solarKwpText = it },
                        label = { Text("Solar (kWp)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_solar_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = battCapText,
                        onValueChange = { battCapText = it },
                        label = { Text("Battery (kWh)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_batt_cap_input")
                    )
                    OutlinedTextField(
                        value = pcsKwText,
                        onValueChange = { pcsKwText = it },
                        label = { Text("PCS (kW)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_pcs_input")
                    )
                    OutlinedTextField(
                        value = limitKwText,
                        onValueChange = { limitKwText = it },
                        label = { Text("Limit (kW)", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_shave_limit_input")
                    )
                }
            }
        }

        // Results KPI Summary Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, labColors.voltagePositive.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("bess_dispatch_summary_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Peak Shaving & Economic Savings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.voltagePositive)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Grid Before", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%.1f", result.maxGridDemandBeforeKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Shaved Peak", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%.1f", result.maxGridDemandAfterKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Shaved kW", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%.1f", result.peakShavingReductionKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
                HorizontalDivider(color = cs.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text("Monthly (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%,.0f", result.monthlySavingsBdt)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Annual (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%,.0f", result.annualSavingsBdt)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Payback", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%.1f", result.simplePaybackYears)} yrs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.primary, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
            }
        }

        // Active Client Job Sync Strip
        activeJob?.let { job ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("bess_active_job_strip")
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FolderShared, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${job.jobCode} · ${job.clientName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Solar ${String.format(Locale.US, "%.1f", job.systemKwp)} kWp · ${job.siteLocation}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = { applySolarToBess(job.systemKwp, job.jobCode) },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("bess_load_job_btn")
                    ) { Text("Load Job") }
                }
            }
        }

        // TOU Tariff & Demand Charge Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("bess_tariff_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Utility TOU Tariff & Demand Charge (${currency.code})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BESS_TOU_PRESETS.forEach { tp ->
                        FilterChip(
                            selected = selectedTariffId == tp.id,
                            onClick = {
                                selectedTariffId = tp.id
                                tariffOffPeakText = tp.offPeak.toString()
                                tariffPeakText = tp.peak.toString()
                                exportTariffText = tp.export.toString()
                                demandChargeText = tp.demandCharge.toString()
                            },
                            label = { Text(tp.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("bess_tariff_preset_${tp.id}")
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tariffOffPeakText,
                        onValueChange = { tariffOffPeakText = it; selectedTariffId = "custom" },
                        label = { Text("Off-Peak", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_offpeak_tariff_input")
                    )
                    OutlinedTextField(
                        value = tariffPeakText,
                        onValueChange = { tariffPeakText = it; selectedTariffId = "custom" },
                        label = { Text("Peak Rate", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_peak_tariff_input")
                    )
                    OutlinedTextField(
                        value = exportTariffText,
                        onValueChange = { exportTariffText = it; selectedTariffId = "custom" },
                        label = { Text("Export", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_export_tariff_input")
                    )
                    OutlinedTextField(
                        value = demandChargeText,
                        onValueChange = { demandChargeText = it; selectedTariffId = "custom" },
                        label = { Text("Demand/kW", maxLines = 1) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("bess_demand_charge_input")
                    )
                }
                Text(
                    "Monthly Bill: ${String.format(Locale.US, "%,.0f", result.monthlyBillWithoutBessBdt)} -> ${String.format(Locale.US, "%,.0f", result.monthlyBillWithBessBdt)} ${currency.code} (Demand saved: ${String.format(Locale.US, "%,.0f", result.demandChargeSavingsBdt)} ${currency.code})",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = cs.onSurfaceVariant
                )
            }
        }

        // Action Bar: Export PDF, Copy, Email, Hand-off to BOQ / Substation
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Client Deliverables & Cross-Tool Handoff", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val r = BessDispatchPdfExporter.sharePdf(context, reportMeta, input, result, currency)
                            statusMsg = if (r.isSuccess) "Exported 2-page BESS report PDF." else "PDF export failed."
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("bess_export_pdf_btn")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            val text = BessDispatchPdfExporter.formatSummary(reportMeta, input, result, currency)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("BESS Peak Shaving", text))
                            statusMsg = "BESS summary copied to clipboard."
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("bess_copy_summary_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Summary", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            onHandoffToLab(
                                "solar_boq_tender_lab",
                                mapOf(
                                    "arrayKw" to String.format(Locale.US, "%.1f", input.solarKwp),
                                    "includeBattery" to "true",
                                    "batteryKwh" to String.format(Locale.US, "%.0f", input.batteryCapacityKwh)
                                )
                            )
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("bess_handoff_boq_btn")
                    ) {
                        Text("Tender BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            BessDispatchPdfExporter.shareEmailSummary(context, reportMeta, input, result, currency)
                            statusMsg = "Opened email composer for BESS summary."
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("bess_email_summary_btn")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email Client", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // 24-Hour Peak Shaving & SoC Chart
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("bess_dispatch_chart")
        ) {
            val axisColor = cs.outlineVariant
            val loadColor = cs.primary
            val shavedColor = labColors.logicHigh
            val limitColor = labColors.warningColor
            val socColor = labColors.voltagePositive
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("24-Hour Grid Peak Shaving & SoC Curve", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Box(Modifier.fillMaxWidth().height(140.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val recs = result.hourlyRecords
                        if (recs.isNotEmpty()) {
                            val maxKw = maxOf(
                                input.peakLoadKw,
                                recs.maxOf { it.loadKw },
                                input.peakShavingLimitKw
                            ).coerceAtLeast(10.0)
                            val padL = 12f
                            val padR = 12f
                            val padT = 10f
                            val padB = 14f
                            val plotW = (size.width - padL - padR).coerceAtLeast(20f)
                            val plotH = (size.height - padT - padB).coerceAtLeast(20f)
                            val stepX = plotW / (recs.size - 1).coerceAtLeast(1)

                            fun yForKw(kw: Double): Float =
                                padT + ((1.0 - (kw.coerceIn(0.0, maxKw) / maxKw)) * plotH).toFloat()

                            // Baseline axes
                            drawLine(axisColor, Offset(padL, size.height - padB), Offset(size.width - padR, size.height - padB), strokeWidth = 2f)

                            // Peak shaving limit dashed line
                            val limY = yForKw(input.peakShavingLimitKw)
                            drawLine(
                                color = limitColor,
                                start = Offset(padL, limY),
                                end = Offset(size.width - padR, limY),
                                strokeWidth = 2.4f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            )

                            val loadPath = Path()
                            val gridPath = Path()
                            val socPath = Path()
                            recs.forEachIndexed { i, rec ->
                                val x = padL + i * stepX
                                val yL = yForKw(rec.loadKw)
                                val yG = yForKw(rec.finalGridKw.coerceAtLeast(0.0))
                                val yS = padT + ((1.0 - (rec.socPercent / 100.0).coerceIn(0.0, 1.0)) * plotH).toFloat()
                                if (i == 0) {
                                    loadPath.moveTo(x, yL)
                                    gridPath.moveTo(x, yG)
                                    socPath.moveTo(x, yS)
                                } else {
                                    loadPath.lineTo(x, yL)
                                    gridPath.lineTo(x, yG)
                                    socPath.lineTo(x, yS)
                                }
                            }
                            drawPath(loadPath, color = loadColor.copy(alpha = 0.45f), style = Stroke(width = 3f, cap = StrokeCap.Round))
                            drawPath(gridPath, color = shavedColor, style = Stroke(width = 4f, cap = StrokeCap.Round))
                            drawPath(socPath, color = socColor, style = Stroke(width = 2.6f, cap = StrokeCap.Round))
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("■ Load kW", style = MaterialTheme.typography.labelSmall, color = loadColor)
                    Text("■ Grid After BESS", style = MaterialTheme.typography.labelSmall, color = shavedColor)
                    Text("--- Limit ${String.format(Locale.US, "%.0f", input.peakShavingLimitKw)} kW", style = MaterialTheme.typography.labelSmall, color = limitColor)
                    Text("■ Battery SoC %", style = MaterialTheme.typography.labelSmall, color = socColor)
                }
            }
        }

        // Warnings
        if (result.warnings.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = labColors.warningColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Dispatch Engineering Notes:", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = labColors.warningColor)
                    result.warnings.forEach { w ->
                        Text("• $w", style = MaterialTheme.typography.bodySmall, color = cs.onSurface)
                    }
                }
            }
        }

        // 24-Hour Dispatch Table
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("24-Hour Hourly Dispatch Schedule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                result.hourlyRecords.forEach { rec ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(String.format(Locale.US, "%02d:00", rec.hour), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.width(48.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Load ${String.format(Locale.US, "%.0f", rec.loadKw)}kW | Solar ${String.format(Locale.US, "%.0f", rec.solarKw)}kW", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                                Text("BESS: ${rec.bessAction} (${String.format(Locale.US, "%.1f", rec.bessPowerKw)}kW) • SoC ${String.format(Locale.US, "%.0f", rec.socPercent)}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = if (rec.bessAction == "DISCHARGE") labColors.voltagePositive else if (rec.bessAction == "CHARGE") labColors.currentFlow else cs.onSurfaceVariant)
                            }
                            Text("Grid: ${String.format(Locale.US, "%.0f", rec.finalGridKw)}kW", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = cs.primary)
                        }
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = labColors.logicHigh.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth().testTag("bess_status_banner")
            ) {
                Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium, color = labColors.logicHigh)
            }
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save BESS Dispatch Preset",
            name = presetName,
            onNameChange = { presetName = it },
            onDismiss = { showSave = false },
            onConfirm = {
                val summary = "Load ${input.peakLoadKw}kW, Solar ${input.solarKwp}kWp, Savings ${String.format(Locale.US, "%,.0f", result.monthlySavingsBdt)} ${currency.code}/mo"
                val data = "peak=${input.peakLoadKw},solar=${input.solarKwp},batt=${input.batteryCapacityKwh},pcs=${input.maxPcsKw},limit=${input.peakShavingLimitKw}"
                onSavePreset("bess_dispatch_lab", presetName, summary, data)
                statusMsg = "Saved preset: $presetName"
                showSave = false
            }
        )
    }
}
