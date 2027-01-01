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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.reference.BatteryBessCatalog
import com.example.domain.reference.BatteryBessDatasheet
import com.example.domain.reference.BatteryCatalogTab
import com.example.domain.reference.BatteryFormFactor
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

@Composable
fun BatteryBessCatalogLabPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current

    var tabName by rememberSaveable { mutableStateOf(BatteryCatalogTab.DIRECTORY.name) }
    var search by rememberSaveable { mutableStateOf("") }
    var formFilter by rememberSaveable { mutableStateOf("All") }
    var detailBattery by remember { mutableStateOf<BatteryBessDatasheet?>(null) }

    var runtimeBatteryId by rememberSaveable { mutableStateOf(BatteryBessCatalog.entries.first().id) }
    var unitCountText by rememberSaveable { mutableStateOf("2") }
    var loadKwText by rememberSaveable { mutableStateOf("1.5") }
    var invEffText by rememberSaveable { mutableStateOf("93") }

    val activeTab = BatteryCatalogTab.entries.firstOrNull { it.name == tabName } ?: BatteryCatalogTab.DIRECTORY

    val filtered = remember(search, formFilter) {
        val q = search.trim()
        BatteryBessCatalog.entries.filter { b ->
            (formFilter == "All" || b.formFactor.label == formFilter) &&
                (q.isEmpty() || b.brand.contains(q, true) || b.model.contains(q, true) ||
                    b.chemistry.contains(q, true) || b.formFactor.label.contains(q, true) ||
                    "${b.energyKwh.toInt()}kwh".contains(q, true))
        }
    }

    val runtimeBat = BatteryBessCatalog.entries.firstOrNull { it.id == runtimeBatteryId } ?: BatteryBessCatalog.entries.first()
    val runtimeRes = remember(runtimeBat, unitCountText, loadKwText, invEffText) {
        BatteryBessCatalog.computeBackupRuntime(
            battery = runtimeBat,
            unitCount = unitCountText.toIntOrNull() ?: 1,
            loadKw = loadKwText.toDoubleOrNull() ?: 1.5,
            inverterEffPct = invEffText.toDoubleOrNull() ?: 93.0
        )
    }

    LaunchedEffect(activeTab, runtimeRes) {
        onReportSnapshot(
            listOf(
                "Catalog Size" to "${BatteryBessCatalog.entries.size} Battery & BESS models",
                "Runtime Selection" to "${unitCountText}× ${runtimeBat.brand} ${runtimeBat.model}",
                "Usable Energy" to "${batFmt(runtimeRes.usableEnergyKwh, 1)} kWh",
                "Backup Runtime" to "${batFmt(runtimeRes.runtimeHours, 1)} hrs @ ${loadKwText} kW"
            ),
            "Runtime (h) = (kWh × DoD × Units) ÷ (Load kW / η_inv)"
        )
    }

    Column(
        modifier = modifier.fillMaxSize().testTag("battery_bess_catalog_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BatteryCatalogTab.entries.forEach { t ->
                FilterChip(
                    selected = activeTab == t,
                    onClick = { tabName = t.name },
                    label = { Text(t.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("bat_tab_${t.name.lowercase()}")
                )
            }
        }

        if (activeTab == BatteryCatalogTab.DIRECTORY) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search Pylontech, Dyness, LUNA, Deye, CATL...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("bat_search_input")
            )
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                BatteryCatalogTab.DIRECTORY -> {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (listOf("All") + BatteryFormFactor.entries.map { it.label }).forEach { ff ->
                            FilterChip(
                                selected = formFilter == ff,
                                onClick = { formFilter = ff },
                                label = { Text(ff, maxLines = 1) },
                                modifier = Modifier.testTag("bat_filter_${ff.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                            )
                        }
                    }
                    Text("${filtered.size} batteries & BESS systems • Tap card for full datasheet", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    filtered.forEach { bat ->
                        Surface(
                            onClick = { detailBattery = bat },
                            shape = RoundedCornerShape(14.dp),
                            color = cs.surfaceContainerLow,
                            border = BorderStroke(1.dp, cs.outlineVariant),
                            modifier = Modifier.fillMaxWidth().testTag("bat_card_${bat.id}")
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${bat.brand} · ${bat.model}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${bat.chemistry} · ${bat.formFactor.label} · ${bat.ipRating}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                                    }
                                    Surface(shape = RoundedCornerShape(6.dp), color = cs.primaryContainer.copy(alpha = 0.5f)) {
                                        Text("${batFmt(bat.energyKwh, if (bat.energyKwh >= 100) 0 else 2)} kWh", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = cs.primary, modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BatMetric("Voltage / Ah", "${batFmt(bat.nominalVoltageV, 1)}V", "${batFmt(bat.capacityAh, 0)} Ah", Modifier.weight(1f))
                                    BatMetric("Usable (${batFmt(bat.usableDodPct, 0)}%)", "${batFmt(bat.usableKwh, 1)} kWh", "Max ${batFmt(bat.maxDischargeKw, 1)} kW", Modifier.weight(1f))
                                    BatMetric("Life / Eff", "${bat.cycleLife} cyc", "${batFmt(bat.roundTripEffPct, 0)}% RTE", Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text(bat.bdNote, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    TextButton(onClick = {
                                        runtimeBatteryId = bat.id
                                        tabName = BatteryCatalogTab.RUNTIME_CALC.name
                                    }) { Text("Runtime") }
                                }
                            }
                        }
                    }
                }

                BatteryCatalogTab.RUNTIME_CALC -> {
                    val statusColor = if (runtimeRes.peakLoadOk) lab.logicHigh else lab.faultColor
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = statusColor.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth().testTag("bat_runtime_card")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${unitCountText}× ${runtimeBat.brand} ${runtimeBat.model}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(if (runtimeRes.peakLoadOk) "SAFE LOAD" else "OVER C-RATE", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = statusColor)
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BatMetric("Backup Time", "${batFmt(runtimeRes.runtimeHours, 2)} h", "@ ${loadKwText} kW AC", Modifier.weight(1f), accent = statusColor)
                                BatMetric("Usable Bank", "${batFmt(runtimeRes.usableEnergyKwh, 1)} kWh", "Total ${batFmt(runtimeRes.totalEnergyKwh, 1)} kWh", Modifier.weight(1f))
                            }
                            Text(runtimeRes.note, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }

                    Text("Select Battery Model", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BatteryBessCatalog.entries.forEach { b ->
                            FilterChip(
                                selected = b.id == runtimeBatteryId,
                                onClick = { runtimeBatteryId = b.id },
                                label = { Text("${b.brand.substringBefore(' ')} ${batFmt(b.energyKwh, 0)}kWh", maxLines = 1) }
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = unitCountText, onValueChange = { unitCountText = it }, label = { Text("Parallel Units") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = loadKwText, onValueChange = { loadKwText = it }, label = { Text("AC Load (kW)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = invEffText, onValueChange = { invEffText = it }, label = { Text("Inv η (%)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onHandoffToLab(
                                    "solar_boq_lab",
                                    mapOf(
                                        "batteryKwh" to batFmt(runtimeRes.totalEnergyKwh, 1),
                                        "batteryModel" to "${runtimeBat.brand} ${runtimeBat.model}"
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("bat_send_boq_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add to BOQ", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onHandoffToLab("bess_lab", emptyMap()) },
                            modifier = Modifier.weight(1f).testTag("bat_open_bess_btn")
                        ) {
                            Text("Open BESS Lab", maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    detailBattery?.let { b ->
        AlertDialog(
            onDismissRequest = { detailBattery = null },
            title = { Text("${b.brand} ${b.model}", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("${b.chemistry} • ${b.formFactor.label}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    HorizontalDivider()
                    BatDetailRow("Nominal Voltage", "${batFmt(b.nominalVoltageV, 1)} V DC")
                    BatDetailRow("Capacity / Energy", "${batFmt(b.capacityAh, 1)} Ah / ${batFmt(b.energyKwh, 2)} kWh")
                    BatDetailRow("Usable (DoD ${batFmt(b.usableDodPct, 0)}%)", "${batFmt(b.usableKwh, 2)} kWh")
                    BatDetailRow("Charge / Discharge C", "${b.maxChargeC}C / ${b.maxDischargeC}C (${batFmt(b.maxDischargeKw, 1)} kW)")
                    BatDetailRow("Cycle Life / RTE", "${b.cycleLife} cycles · ${batFmt(b.roundTripEffPct, 1)}%")
                    BatDetailRow("BMS Protocol", b.bmsProtocol)
                    BatDetailRow("IP / Max Parallel", "${b.ipRating} · up to ${b.maxParallelUnits} units")
                    BatDetailRow("Dimensions / Weight", "${b.dimensionsMm} mm · ${batFmt(b.weightKg, 1)} kg")
                    BatDetailRow("Warranty", "${b.warrantyYr} years")
                    Text(b.bdNote, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            },
            confirmButton = {
                Button(onClick = {
                    detailBattery = null
                    onHandoffToLab(
                        "solar_boq_lab",
                        mapOf(
                            "batteryKwh" to batFmt(b.energyKwh, 1),
                            "batteryModel" to "${b.brand} ${b.model}"
                        )
                    )
                }) { Text("Add to BOQ") }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("${b.brand} ${b.model}", "${b.nominalVoltageV}V ${b.capacityAh}Ah (${b.energyKwh} kWh) | DoD ${b.usableDodPct}% | ${b.cycleLife} cycles | ${b.bmsProtocol} | ${b.ipRating}"))
                    }) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy")
                    }
                    TextButton(onClick = { detailBattery = null }) { Text("Close") }
                }
            }
        )
    }
}

@Composable
private fun BatMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(9.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)), modifier = modifier) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun BatDetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(8.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
}

private fun batFmt(v: Double, digits: Int) = String.format(Locale.US, "%.${digits}f", v)
