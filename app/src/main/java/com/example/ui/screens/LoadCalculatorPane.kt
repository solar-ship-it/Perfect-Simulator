package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.*
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.UUID

private const val LOAD_LAB_KEY = "load_lab"

@Composable
fun LoadCalculatorPane(
    currency: AppCurrency = AppCurrency.BDT,
    onSelectCurrency: (AppCurrency) -> Unit = {},
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == LOAD_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var activeCurrency by remember(currency) { mutableStateOf(currency) }
    var supplySystem by remember { mutableStateOf(SupplySystemType.SINGLE_PHASE_230) }
    var voltageText by remember { mutableStateOf("230") }
    var diversityPercent by remember { mutableStateOf("80") }
    var marginPercent by remember { mutableStateOf("20") }
    var tariffText by remember { mutableStateOf(currency.defaultTariffPerKwh.toString()) }
    var showSystemSettings by remember { mutableStateOf(false) }

    var lineItems by remember {
        mutableStateOf(LoadCalculatorEngine.buildQuickFacilityBundle("home_2bhk"))
    }

    var showPresetPicker by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<LoadLineItem?>(null) }

    val summary = remember(lineItems, supplySystem, voltageText, diversityPercent, marginPercent, tariffText) {
        LoadCalculatorEngine.calculate(
            items = lineItems,
            supplySystem = supplySystem,
            systemVoltage = voltageText.toDoubleOrNull() ?: supplySystem.defaultVoltage,
            diversityPercent = diversityPercent.toDoubleOrNull() ?: 100.0,
            futureMarginPercent = marginPercent.toDoubleOrNull() ?: 0.0,
            tariffPerKwh = tariffText.toDoubleOrNull() ?: activeCurrency.defaultTariffPerKwh
        )
    }

    fun addOrIncrementPreset(preset: AppliancePreset) {
        val existingIdx = lineItems.indexOfFirst { it.name == preset.name && it.ratedWatts == preset.approxWatts }
        lineItems = if (existingIdx >= 0) {
            lineItems.toMutableList().apply {
                val cur = this[existingIdx]
                this[existingIdx] = cur.copy(quantity = cur.quantity + 1, enabled = true)
            }
        } else {
            lineItems + LoadLineItem(
                id = UUID.randomUUID().toString(),
                name = preset.name,
                groupLabel = preset.group.label,
                ratedWatts = preset.approxWatts,
                quantity = 1,
                powerFactor = preset.powerFactor,
                surgeFactor = preset.surgeFactor,
                hoursPerDay = preset.defaultHoursPerDay
            )
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Total Engineering Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth().testTag("load_summary_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Home & Industrial Total Load", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "${summary.activeItemCount} types • ${summary.totalUnitsCount} units • ${supplySystem.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    saveName = "Load ${formatKw(summary.demandWatts)}kW (${activeCurrency.code})"
                                    showSaveDialog = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("load_save_preset_btn")
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom load preset", tint = MaterialTheme.colorScheme.primary)
                            }
                            CopyIconButton(
                                textToCopy = "Load Summary (${supplySystem.label}): Connected=${formatKw(summary.connectedWatts)} kW, Demand=${formatKw(summary.demandWatts)} kW (${formatKw(summary.totalVa)} kVA, PF ${String.format("%.2f", summary.weightedPowerFactor)}), Current=${String.format("%.1f", summary.runningCurrentA)} A, Breaker=${summary.recommendedBreakerA}A, Cable=${summary.recommendedCopperMm2}mm², Est.=${activeCurrency.formatAmount(summary.estimatedMonthlyCost)}/mo",
                                contentDescription = "Copy load summary",
                                testTag = "copy_load_result_btn"
                            )
                            TextButton(onClick = { showSystemSettings = !showSystemSettings }) {
                                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (showSystemSettings) "Hide Supply" else "Setup")
                            }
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
                                        if (parts.size >= 6) {
                                            supplySystem = SupplySystemType.entries.firstOrNull { it.name == parts[0] } ?: SupplySystemType.SINGLE_PHASE_230
                                            voltageText = parts[1]
                                            diversityPercent = parts[2]
                                            marginPercent = parts[3]
                                            tariffText = parts[4]
                                            val decodedItems = parts[5].split(";;").mapNotNull { entry ->
                                                val f = entry.split('~')
                                                if (f.size >= 8) {
                                                    LoadLineItem(
                                                        id = UUID.randomUUID().toString(),
                                                        name = f[0],
                                                        groupLabel = f[1],
                                                        ratedWatts = f[2].toDoubleOrNull() ?: 0.0,
                                                        quantity = f[3].toIntOrNull() ?: 1,
                                                        powerFactor = f[4].toDoubleOrNull() ?: 0.9,
                                                        surgeFactor = f[5].toDoubleOrNull() ?: 1.0,
                                                        hoursPerDay = f[6].toDoubleOrNull() ?: 1.0,
                                                        enabled = f[7].toBoolean()
                                                    )
                                                } else null
                                            }
                                            if (decodedItems.isNotEmpty()) lineItems = decodedItems
                                        }
                                    },
                                    onDelete = { onDeletePreset(preset.id) }
                                )
                            }
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LoadMetricBox(
                            label = "Connected",
                            value = "${formatKw(summary.connectedWatts)} kW",
                            sub = "${summary.connectedWatts.toInt()} W",
                            color = labColors.voltagePositive,
                            modifier = Modifier.weight(1f)
                        )
                        LoadMetricBox(
                            label = "Demand (${diversityPercent}%)",
                            value = "${formatKw(summary.demandWatts)} kW",
                            sub = "${formatKw(summary.totalVa)} kVA • PF ${String.format("%.2f", summary.weightedPowerFactor)}",
                            color = labColors.currentFlow,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LoadMetricBox(
                            label = "Current & Breaker",
                            value = "${String.format("%.1f", summary.runningCurrentA)} A",
                            sub = "${summary.recommendedBreakerA}A MCB • ${summary.recommendedCopperMm2}mm² Cu",
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        LoadMetricBox(
                            label = "Backup & Energy",
                            value = "${String.format("%.1f", summary.recommendedGeneratorKva)} kVA",
                            sub = "${String.format("%.1f", summary.dailyEnergyKwh)} kWh/d • ${activeCurrency.formatAmount(summary.estimatedMonthlyCost)}/mo",
                            color = labColors.traceChannels[2],
                            modifier = Modifier.weight(1f).testTag("load_monthly_cost_box")
                        )
                    }

                    Text(
                        "Peak Starting Surge: ${formatKw(summary.peakSurgeWatts)} kW  |  Reactive: ${formatKw(summary.totalVar)} kVAr",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Currency:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        AppCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = activeCurrency == cur,
                                onClick = {
                                    activeCurrency = cur
                                    tariffText = cur.defaultTariffPerKwh.toString()
                                    onSelectCurrency(cur)
                                },
                                label = { Text(cur.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("load_currency_${cur.code.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // Expandable Supply & Diversity Settings
        if (showSystemSettings) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Supply System & Diversity", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SupplySystemType.entries.forEach { sys ->
                                FilterChip(
                                    selected = supplySystem == sys,
                                    onClick = {
                                        supplySystem = sys
                                        voltageText = sys.defaultVoltage.toInt().toString()
                                    },
                                    label = { Text(sys.label) }
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = voltageText,
                                onValueChange = { voltageText = it },
                                label = { Text("Voltage (V)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = diversityPercent,
                                onValueChange = { diversityPercent = it },
                                label = { Text("Diversity (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = marginPercent,
                                onValueChange = { marginPercent = it },
                                label = { Text("Margin (%)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = tariffText,
                                onValueChange = { tariffText = it },
                                label = { Text("Tariff (${activeCurrency.unitSymbol}/kWh ${activeCurrency.code})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("load_tariff_input")
                            )
                        }
                    }
                }
            }
        }

        // Adding Options Action Bar
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showPresetPicker = true },
                    modifier = Modifier.weight(1f).testTag("add_preset_appliance_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Appliance")
                }
                FilledTonalButton(
                    onClick = { showCustomDialog = true },
                    modifier = Modifier.weight(1f).testTag("add_custom_appliance_btn")
                ) {
                    Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Custom Load")
                }
            }
        }

        // Quick Facility Bundles
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AssistChip(
                    onClick = {
                        supplySystem = SupplySystemType.SINGLE_PHASE_230
                        voltageText = "230"
                        lineItems = LoadCalculatorEngine.buildQuickFacilityBundle("home_2bhk")
                    },
                    label = { Text("2BHK Home") },
                    leadingIcon = { Icon(Icons.Default.Home, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {
                        supplySystem = SupplySystemType.SINGLE_PHASE_230
                        voltageText = "230"
                        lineItems = LoadCalculatorEngine.buildQuickFacilityBundle("home_3bhk_ev")
                    },
                    label = { Text("3BHK + EV") },
                    leadingIcon = { Icon(Icons.Default.EvStation, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {
                        supplySystem = SupplySystemType.THREE_PHASE_400
                        voltageText = "400"
                        lineItems = LoadCalculatorEngine.buildQuickFacilityBundle("small_workshop")
                    },
                    label = { Text("Workshop 3φ") },
                    leadingIcon = { Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = {
                        supplySystem = SupplySystemType.THREE_PHASE_400
                        voltageText = "400"
                        lineItems = LoadCalculatorEngine.buildQuickFacilityBundle("factory_floor")
                    },
                    label = { Text("Factory 3φ") },
                    leadingIcon = { Icon(Icons.Default.Factory, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { lineItems = emptyList() },
                    label = { Text("Clear All") },
                    leadingIcon = { Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        // Empty State or Added Appliances List
        if (lineItems.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.ElectricalServices, contentDescription = null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.primary)
                        Text("No Appliances Added Yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Tap 'Add Appliance' for home & industrial presets, 'Custom Load' for W/kW/HP/kVA entry, or pick a quick facility bundle above.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(lineItems, key = { it.id }) { item ->
                Card(
                    onClick = { editingItem = item },
                    modifier = Modifier.fillMaxWidth().testTag("load_item_${item.id}")
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { checked ->
                                lineItems = lineItems.map { if (it.id == item.id) it.copy(enabled = checked) else it }
                            }
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Text(
                                "${item.ratedWatts.toInt()}W × ${item.quantity} = ${item.totalWatts.toInt()}W • PF ${item.powerFactor} • ${item.hoursPerDay}h/d",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = if (item.enabled) labColors.voltagePositive else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    lineItems = if (item.quantity <= 1) {
                                        lineItems.filterNot { it.id == item.id }
                                    } else {
                                        lineItems.map { if (it.id == item.id) it.copy(quantity = it.quantity - 1) else it }
                                    }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                            }
                            Text(
                                "${item.quantity}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = {
                                    lineItems = lineItems.map { if (it.id == item.id) it.copy(quantity = it.quantity + 1) else it }
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase quantity")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPresetPicker) {
        AppliancePresetPickerDialog(
            onDismiss = { showPresetPicker = false },
            onSelectPreset = { preset -> addOrIncrementPreset(preset) }
        )
    }

    if (showCustomDialog) {
        CustomApplianceDialog(
            initialItem = null,
            onDismiss = { showCustomDialog = false },
            onSave = { newItem ->
                lineItems = lineItems + newItem
                showCustomDialog = false
            }
        )
    }

    editingItem?.let { current ->
        CustomApplianceDialog(
            initialItem = current,
            onDismiss = { editingItem = null },
            onSave = { updated ->
                lineItems = lineItems.map { if (it.id == current.id) updated else it }
                editingItem = null
            },
            onDelete = {
                lineItems = lineItems.filterNot { it.id == current.id }
                editingItem = null
            }
        )
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Load Profile Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "Load ${formatKw(summary.demandWatts)}kW" }
                val summaryText = "${formatKw(summary.demandWatts)}kW • ${summary.totalUnitsCount} units"
                val encodedItems = lineItems.joinToString(";;") { item ->
                    val safeName = item.name.replace('|', ' ').replace('~', ' ').replace(";;", " ")
                    val safeGroup = item.groupLabel.replace('|', ' ').replace('~', ' ').replace(";;", " ")
                    "$safeName~$safeGroup~${item.ratedWatts}~${item.quantity}~${item.powerFactor}~${item.surgeFactor}~${item.hoursPerDay}~${item.enabled}"
                }
                onSavePreset(
                    LOAD_LAB_KEY,
                    label,
                    summaryText,
                    "${supplySystem.name}|$voltageText|$diversityPercent|$marginPercent|$tariffText|$encodedItems"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun LoadMetricBox(
    label: String,
    value: String,
    sub: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(sub, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun AppliancePresetPickerDialog(
    onDismiss: () -> Unit,
    onSelectPreset: (AppliancePreset) -> Unit
) {
    var envFilter by remember { mutableStateOf(LoadEnvironment.ALL) }
    var search by remember { mutableStateOf("") }
    var addedCount by remember { mutableIntStateOf(0) }

    val filtered = remember(envFilter, search) {
        LoadCalculatorEngine.presets.filter { p ->
            (envFilter == LoadEnvironment.ALL || p.group.environment == envFilter) &&
                (search.isBlank() || p.name.contains(search, ignoreCase = true) || p.group.label.contains(search, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Add Home & Industrial Appliance")
                if (addedCount > 0) {
                    Text("$addedCount added to load list", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search AC, pump, motor, welder, EV...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LoadEnvironment.entries.forEach { env ->
                        FilterChip(selected = envFilter == env, onClick = { envFilter = env }, label = { Text(env.label) })
                    }
                }
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filtered, key = { it.id }) { preset ->
                        Card(
                            onClick = {
                                onSelectPreset(preset)
                                addedCount++
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(preset.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${preset.group.label} • ${preset.approxWatts.toInt()} W • PF ${preset.powerFactor}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(Icons.Default.AddCircle, contentDescription = "Add ${preset.name}", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
private fun CustomApplianceDialog(
    initialItem: LoadLineItem?,
    onDismiss: () -> Unit,
    onSave: (LoadLineItem) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialItem?.name ?: "Custom Motor / Appliance") }
    var powerStr by remember { mutableStateOf(initialItem?.ratedWatts?.toString() ?: "1500") }
    var powerUnit by remember { mutableStateOf(PowerInputUnit.WATTS) }
    var qtyStr by remember { mutableStateOf(initialItem?.quantity?.toString() ?: "1") }
    var pfStr by remember { mutableStateOf(initialItem?.powerFactor?.toString() ?: "0.90") }
    var surgeStr by remember { mutableStateOf(initialItem?.surgeFactor?.toString() ?: "1.5") }
    var hoursStr by remember { mutableStateOf(initialItem?.hoursPerDay?.toString() ?: "4.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initialItem == null) "Add Custom Electrical Load" else "Edit Load Item") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Appliance / Machine Name") }, singleLine = true)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PowerInputUnit.entries.forEach { u ->
                        FilterChip(selected = powerUnit == u, onClick = { powerUnit = u }, label = { Text(u.symbol) })
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = powerStr,
                        onValueChange = { powerStr = it },
                        label = { Text("Rated (${powerUnit.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Qty") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.6f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pfStr,
                        onValueChange = { pfStr = it },
                        label = { Text("PF (0.1–1)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = surgeStr,
                        onValueChange = { surgeStr = it },
                        label = { Text("Surge (×)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = hoursStr,
                        onValueChange = { hoursStr = it },
                        label = { Text("Hrs/Day") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val pf = (pfStr.toDoubleOrNull() ?: 0.9).coerceIn(0.1, 1.0)
                val watts = LoadCalculatorEngine.toWatts(powerStr.toDoubleOrNull() ?: 1000.0, powerUnit, pf)
                onSave(
                    LoadLineItem(
                        id = initialItem?.id ?: UUID.randomUUID().toString(),
                        name = name.ifBlank { "Custom Load" },
                        groupLabel = initialItem?.groupLabel ?: "Custom Load",
                        ratedWatts = watts,
                        quantity = (qtyStr.toIntOrNull() ?: 1).coerceIn(1, 1000),
                        powerFactor = pf,
                        surgeFactor = (surgeStr.toDoubleOrNull() ?: 1.0).coerceIn(1.0, 10.0),
                        hoursPerDay = (hoursStr.toDoubleOrNull() ?: 4.0).coerceIn(0.0, 24.0),
                        enabled = initialItem?.enabled ?: true
                    )
                )
            }) { Text(if (initialItem == null) "Add Load" else "Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Remove", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

private fun formatKw(watts: Double): String = String.format("%.2f", watts / 1000.0)
