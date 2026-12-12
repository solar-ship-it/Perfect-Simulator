package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class ConverterGroupFilter(val label: String) {
    ALL("All"),
    POWER_ENERGY("Power & Energy"),
    CURRENT_VOLTAGE("Current & Voltage"),
    SI_UNITS("SI Unit Scales"),
    WIRE_AC("Wire & AC")
}

private sealed class ConverterGridItem(
    val id: String,
    val title: String,
    val badge: String,
    val subtitle: String,
    val group: ConverterGroupFilter,
    val isFeatured: Boolean = false
) {
    data class FormulaConv(
        val spec: EngineeringCalculatorSpec,
        val convGroup: ConverterGroupFilter
    ) : ConverterGridItem(
        id = spec.id,
        title = spec.title.removeSuffix(" Calculator"),
        badge = if (convGroup == ConverterGroupFilter.POWER_ENERGY) "Power/Energy" else "Amps/Volts",
        subtitle = spec.inputs.take(2).joinToString(", ") {
            if (it.unit.isNotEmpty()) it.unit else it.label
        }.let { "Inputs: $it" },
        group = convGroup
    )

    data object WireGauge : ConverterGridItem(
        id = "special_wire_gauge",
        title = "Wire Gauge (AWG / mm²)",
        badge = "Conductor",
        subtitle = "AWG, kcmil, Ω/km & ampacity",
        group = ConverterGroupFilter.WIRE_AC,
        isFeatured = true
    )

    data object AcWaveform : ConverterGridItem(
        id = "special_ac_wave",
        title = "AC RMS / Peak / Avg",
        badge = "Waveform",
        subtitle = "Sine, Square, Triangle & Rectified",
        group = ConverterGroupFilter.WIRE_AC,
        isFeatured = true
    )

    data class SiUnitCategory(val category: UnitCategorySpec) : ConverterGridItem(
        id = "unit_${category.id}",
        title = category.title,
        badge = "${category.units.size} units",
        subtitle = category.description,
        group = ConverterGroupFilter.SI_UNITS
    )
}

private fun classifyFormulaConverterGroup(spec: EngineeringCalculatorSpec): ConverterGroupFilter {
    val id = spec.id
    return if (
        id.startsWith("kw_") ||
        id.startsWith("kva_") ||
        id.startsWith("kwh_") ||
        id.startsWith("va_") ||
        id.startsWith("watts_to_joules") ||
        id.startsWith("watts_to_kwh") ||
        id.startsWith("watts_to_va") ||
        id.startsWith("joules_to_watts")
    ) {
        ConverterGroupFilter.POWER_ENERGY
    } else {
        ConverterGroupFilter.CURRENT_VOLTAGE
    }
}

private fun converterIconAndColor(
    item: ConverterGridItem,
    primary: Color,
    voltage: Color,
    current: Color,
    warning: Color,
    logicHigh: Color
): Pair<ImageVector, Color> = when (item) {
    ConverterGridItem.WireGauge -> Icons.Default.Cable to warning
    ConverterGridItem.AcWaveform -> Icons.Default.Waves to logicHigh
    is ConverterGridItem.SiUnitCategory -> Icons.Default.Straighten to primary
    is ConverterGridItem.FormulaConv -> {
        if (item.convGroup == ConverterGroupFilter.POWER_ENERGY) {
            Icons.Default.Bolt to voltage
        } else {
            Icons.Default.SwapHoriz to current
        }
    }
}

@Composable
fun ConvertersScreen(
    onSwitchToCalculators: () -> Unit = {},
    currency: com.example.domain.model.AppCurrency = com.example.domain.model.AppCurrency.BDT,
    onSetCurrency: (com.example.domain.model.AppCurrency) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedGroup by rememberSaveable { mutableStateOf(ConverterGroupFilter.ALL) }

    val allConverters = remember {
        val electricalConversions = ElectricalConversionCalculators.all
            .filter { it.category == "Electrical Conversions" }
            .map { spec ->
                ConverterGridItem.FormulaConv(spec, classifyFormulaConverterGroup(spec))
            }
        val special = listOf(
            ConverterGridItem.WireGauge,
            ConverterGridItem.AcWaveform
        )
        val siCategories = ElectricalUnitConverters.categories.map {
            ConverterGridItem.SiUnitCategory(it)
        }
        special + electricalConversions + siCategories
    }

    val filtered = remember(allConverters, search, selectedGroup) {
        allConverters.filter { item ->
            (selectedGroup == ConverterGroupFilter.ALL || item.group == selectedGroup) &&
                (search.isBlank() ||
                    item.title.contains(search, ignoreCase = true) ||
                    item.badge.contains(search, ignoreCase = true) ||
                    item.subtitle.contains(search, ignoreCase = true) ||
                    (item is ConverterGridItem.SiUnitCategory &&
                        item.category.units.any { u ->
                            u.symbol.contains(search, ignoreCase = true) ||
                                u.name.contains(search, ignoreCase = true)
                        }))
        }
    }

    val selectedItem = remember(allConverters, selectedId) {
        selectedId?.let { id -> allConverters.firstOrNull { it.id == id } }
    }

    if (selectedItem != null) {
        BackHandler { selectedId = null }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (selectedItem == null) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Converters",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${allConverters.size} electrical & unit converters • Tap one to open",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ToolsPageSwitcher(
                isConvertersPage = true,
                onSelectCalculators = onSwitchToCalculators,
                onSelectConverters = {}
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search Amps to kW, kVA, Volts, Watts, AWG, Tesla...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("converter_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ConverterGroupFilter.entries.forEach { grp ->
                    FilterChip(
                        selected = selectedGroup == grp,
                        onClick = { selectedGroup = grp },
                        label = { Text(grp.label, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("conv_group_chip_${grp.name.lowercase()}")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No converters match \"$search\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    val cols = when {
                        maxWidth >= 840.dp -> 4
                        maxWidth >= 560.dp -> 3
                        else -> 2
                    }
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(cols),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp),
                        modifier = Modifier.fillMaxSize().testTag("converters_grid")
                    ) {
                    items(filtered, key = { it.id }) { item ->
                        val (icon, accent) = converterIconAndColor(
                            item = item,
                            primary = primaryColor,
                            voltage = labColors.voltagePositive,
                            current = labColors.currentFlow,
                            warning = labColors.warningColor,
                            logicHigh = labColors.logicHigh
                        )
                        EngineeringGridCard(
                            title = item.title,
                            badge = item.badge,
                            subtitle = item.subtitle,
                            icon = icon,
                            accentColor = accent,
                            isFeatured = item.isFeatured,
                            onClick = { selectedId = item.id },
                            modifier = Modifier.testTag("conv_grid_card_${item.id}")
                        )
                    }
                }
                }
            }
        } else {
            SingleToolHeaderBar(
                title = when (selectedItem) {
                    is ConverterGridItem.FormulaConv -> selectedItem.spec.title
                    else -> selectedItem.title
                },
                subtitle = selectedItem.group.label,
                onBack = { selectedId = null },
                backTestTag = "conv_detail_back_btn"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (selectedItem) {
                is ConverterGridItem.FormulaConv -> SingleFormulaCalculatorView(
                    spec = selectedItem.spec,
                    currency = currency,
                    onSetCurrency = onSetCurrency,
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.WireGauge -> WireGaugeConverterCard(
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.AcWaveform -> AcWaveformConverterCard(
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.SiUnitCategory -> SingleUnitCategoryConverterView(
                    category = selectedItem.category,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SingleUnitCategoryConverterView(
    category: UnitCategorySpec,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var inputText by remember(category.id) { mutableStateOf("1") }
    var fromUnitId by remember(category.id) { mutableStateOf(category.units.first().id) }
    var toUnitId by remember(category.id) {
        mutableStateOf(category.units.getOrElse(1) { category.units.first() }.id)
    }

    val parsedVal = inputText.toDoubleOrNull() ?: 0.0
    val converted = remember(category.id, parsedVal, fromUnitId, toUnitId) {
        category.convert(parsedVal, fromUnitId, toUnitId)
    }
    val allEquivalents = remember(category.id, parsedVal, fromUnitId) {
        category.convertToAll(parsedVal, fromUnitId)
    }
    val fromUnit = category.units.firstOrNull { it.id == fromUnitId } ?: category.units.first()
    val toUnit = category.units.firstOrNull { it.id == toUnitId } ?: category.units.first()

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().testTag("unit_converter_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(category.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        label = { Text("Value (${fromUnit.symbol})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("unit_value_input")
                    )
                    IconButton(
                        onClick = {
                            val tmp = fromUnitId
                            fromUnitId = toUnitId
                            toUnitId = tmp
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("swap_units_btn")
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = "Swap From and To Units")
                    }
                }

                Text("From Unit:", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    category.units.forEach { u ->
                        FilterChip(
                            selected = fromUnitId == u.id,
                            onClick = { fromUnitId = u.id },
                            label = { Text(u.symbol) }
                        )
                    }
                }

                Text("To Unit:", style = MaterialTheme.typography.labelMedium)
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    category.units.forEach { u ->
                        FilterChip(
                            selected = toUnitId == u.id,
                            onClick = { toUnitId = u.id },
                            label = { Text(u.symbol) }
                        )
                    }
                }

                HorizontalDivider()
                Text(
                    "${ElectricalUnitConverters.formatValue(parsedVal)} ${fromUnit.symbol} = ${ElectricalUnitConverters.formatValue(converted)} ${toUnit.symbol}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = labColors.voltagePositive,
                    modifier = Modifier.testTag("unit_converter_result")
                )
            }
        }

        Text("All Equivalent ${category.title} Units", style = MaterialTheme.typography.labelLarge)
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(allEquivalents, key = { it.first.id }) { (unit, value) ->
                Card(
                    onClick = { toUnitId = unit.id },
                    colors = CardDefaults.cardColors(
                        containerColor = if (unit.id == toUnitId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(unit.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(unit.symbol, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text(
                            "${ElectricalUnitConverters.formatValue(value)} ${unit.symbol}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = labColors.currentFlow
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WireGaugeConverterCard(modifier: Modifier = Modifier) {
    val labColors = LocalLabColors.current
    var areaInput by remember { mutableStateOf("4.0") }
    val areaMm2 = (areaInput.toDoubleOrNull() ?: 4.0).coerceAtLeast(0.01)
    val kcmil = ElectricalUnitConverters.areaMm2ToKcmil(areaMm2)
    val awgEst = ElectricalUnitConverters.areaMm2ToAwgNumeric(areaMm2)
    val cuOhmKm = 17.241 / areaMm2

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Conductor Cross-Section & AWG Converter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = areaInput,
                    onValueChange = { areaInput = it },
                    label = { Text("Cross-Sectional Area (mm²)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("wire_area_input")
                )
                Text(
                    "kcmil: ${ElectricalUnitConverters.formatValue(kcmil)} MCM  |  Est. AWG: ${String.format("%.1f", awgEst)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.voltagePositive,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Copper DC R @ 20°C: ${ElectricalUnitConverters.formatValue(cuOhmKm)} Ω/km",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodySmall,
                    color = labColors.currentFlow
                )
            }
        }

        Text("Standard AWG Reference Table (Tap to Load mm²)", style = MaterialTheme.typography.labelLarge)
        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(ElectricalUnitConverters.wireGaugeTable, key = { it.awgLabel }) { row ->
                Card(
                    onClick = { areaInput = row.areaMm2.toString() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(row.awgLabel, fontWeight = FontWeight.Bold)
                            Text("${row.areaMm2} mm² • ${row.kcmil} kcmil", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${row.ampacity75C} A (75°C Cu)", color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("${row.ohmPerKmCu} Ω/km", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AcWaveformConverterCard(modifier: Modifier = Modifier) {
    val labColors = LocalLabColors.current
    var waveform by remember { mutableStateOf(AcWaveformType.SINE) }
    var inputIsRms by remember { mutableStateOf(true) }
    var vInput by remember { mutableStateOf("230") }

    val num = (vInput.toDoubleOrNull() ?: 230.0)
    val values = remember(num, waveform, inputIsRms) {
        if (inputIsRms) ElectricalUnitConverters.convertAcWaveformFromVrms(num, waveform)
        else ElectricalUnitConverters.convertAcWaveformFromVpeak(num, waveform)
    }

    LazyColumn(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("AC Waveform RMS / Peak / Average Converter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AcWaveformType.entries.forEach { wf ->
                            FilterChip(selected = waveform == wf, onClick = { waveform = wf }, label = { Text(wf.label) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = inputIsRms, onClick = { inputIsRms = true }, label = { Text("Input is Vrms") })
                        FilterChip(selected = !inputIsRms, onClick = { inputIsRms = false }, label = { Text("Input is Vpeak") })
                    }
                    OutlinedTextField(
                        value = vInput,
                        onValueChange = { vInput = it },
                        label = { Text(if (inputIsRms) "RMS Voltage (Vrms)" else "Peak Amplitude (Vpk)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("ac_wave_input")
                    )
                    HorizontalDivider()
                    val rows = listOf(
                        "RMS Voltage (Vrms)" to "${ElectricalUnitConverters.formatValue(values.vRms)} V",
                        "Peak Amplitude (Vpk)" to "${ElectricalUnitConverters.formatValue(values.vPeak)} V",
                        "Peak-to-Peak (Vpp)" to "${ElectricalUnitConverters.formatValue(values.vPp)} V",
                        "Rectified / Half-Cycle Avg" to "${ElectricalUnitConverters.formatValue(values.vAvgDc)} V",
                        "Crest Factor (Vpk / Vrms)" to ElectricalUnitConverters.formatValue(values.crestFactor),
                        "Form Factor (Vrms / Vavg)" to ElectricalUnitConverters.formatValue(values.formFactor)
                    )
                    rows.forEach { (k, v) ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(k, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Text(v, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = labColors.voltagePositive)
                        }
                    }
                }
            }
        }
    }
}
