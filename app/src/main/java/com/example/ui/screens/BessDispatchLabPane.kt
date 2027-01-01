package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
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
import com.example.domain.calculators.BessDispatchEngine
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun BessDispatchLabPane(
    currency: AppCurrency = AppCurrency.BDT,
    savedPresets: List<com.example.data.settings.SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var peakLoadText by remember { mutableStateOf("500.0") }
    var solarKwpText by remember { mutableStateOf("400.0") }
    var battCapText by remember { mutableStateOf("800.0") }
    var pcsKwText by remember { mutableStateOf("250.0") }
    var limitKwText by remember { mutableStateOf("350.0") }
    var tariffOffPeakText by remember { mutableStateOf("8.5") }
    var tariffPeakText by remember { mutableStateOf("14.5") }

    var showSave by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("Factory Peak Shaving BESS") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val input = remember(peakLoadText, solarKwpText, battCapText, pcsKwText, limitKwText, tariffOffPeakText, tariffPeakText) {
        BessDispatchInput(
            peakLoadKw = peakLoadText.toDoubleOrNull() ?: 500.0,
            solarKwp = solarKwpText.toDoubleOrNull() ?: 400.0,
            batteryCapacityKwh = battCapText.toDoubleOrNull() ?: 800.0,
            maxPcsKw = pcsKwText.toDoubleOrNull() ?: 250.0,
            peakShavingLimitKw = limitKwText.toDoubleOrNull() ?: 350.0,
            gridTariffOffPeakBdt = tariffOffPeakText.toDoubleOrNull() ?: 8.5,
            gridTariffPeakBdt = tariffPeakText.toDoubleOrNull() ?: 14.5
        )
    }

    val result = remember(input) { BessDispatchEngine.simulate(input) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("bess_dispatch_lab_pane"),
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
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.BatteryChargingFull, contentDescription = null, tint = labColors.voltagePositive)
                    Column {
                        Text("Dynamic BESS Peak Shaving & Dispatch", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("24-Hour Microgrid Load Dispatch & Monthly Tariff Savings", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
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
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Microgrid & Battery Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = peakLoadText,
                        onValueChange = { peakLoadText = it },
                        label = { Text("Peak Load (kW)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bess_peak_load_input")
                    )
                    OutlinedTextField(
                        value = solarKwpText,
                        onValueChange = { solarKwpText = it },
                        label = { Text("Solar (kWp)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bess_solar_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = battCapText,
                        onValueChange = { battCapText = it },
                        label = { Text("Battery (kWh)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bess_batt_cap_input")
                    )
                    OutlinedTextField(
                        value = pcsKwText,
                        onValueChange = { pcsKwText = it },
                        label = { Text("PCS Power (kW)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("bess_pcs_input")
                    )
                    OutlinedTextField(
                        value = limitKwText,
                        onValueChange = { limitKwText = it },
                        label = { Text("Shave Limit (kW)") },
                        singleLine = true,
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
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Peak Shaving & Economic Savings", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.voltagePositive)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Grid Demand Before", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%.1f", result.maxGridDemandBeforeKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Grid Demand After (Shaved)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%.1f", result.maxGridDemandAfterKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Demand Reduction", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%.1f", result.peakShavingReductionKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
                HorizontalDivider(color = cs.outlineVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Monthly Savings (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%,.0f", result.monthlySavingsBdt)} ${currency.code}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Annual Savings (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%,.0f", result.annualSavingsBdt)} ${currency.code}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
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
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text(String.format(java.util.Locale.US, "%02d:00", rec.hour), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.width(48.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Load ${String.format(java.util.Locale.US, "%.0f", rec.loadKw)}kW | Solar ${String.format(java.util.Locale.US, "%.0f", rec.solarKw)}kW", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                                Text("BESS: ${rec.bessAction} (${String.format(java.util.Locale.US, "%.1f", rec.bessPowerKw)}kW) • SoC ${String.format(java.util.Locale.US, "%.0f", rec.socPercent)}%", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = if (rec.bessAction == "DISCHARGE") labColors.voltagePositive else if (rec.bessAction == "CHARGE") labColors.currentFlow else cs.onSurfaceVariant)
                            }
                            Text("Grid: ${String.format(java.util.Locale.US, "%.0f", rec.finalGridKw)}kW", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = cs.primary)
                        }
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = labColors.logicHigh.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth()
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
                val summary = "Load ${input.peakLoadKw}kW, Solar ${input.solarKwp}kWp, Savings ${String.format(java.util.Locale.US, "%,.0f", result.monthlySavingsBdt)} BDT/mo"
                val data = "peak=${input.peakLoadKw},solar=${input.solarKwp},batt=${input.batteryCapacityKwh},pcs=${input.maxPcsKw},limit=${input.peakShavingLimitKw}"
                onSavePreset("bess_dispatch_lab", presetName, summary, data)
                statusMsg = "Saved preset: $presetName"
                showSave = false
            }
        )
    }
}
