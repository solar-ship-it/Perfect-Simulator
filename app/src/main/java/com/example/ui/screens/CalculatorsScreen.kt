package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.*
import com.example.domain.model.CircuitProject
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

enum class CalcWorkbenchTab(val label: String) {
    BESS_CALCULATOR("BESS"),
    SOLAR_ROI("Solar ROI"),
    LOAD_CALCULATOR("Load"),
    ELECTRICAL_CONVERTERS("Converters"),
    UNIT_CONVERTERS("Units"),
    POWER_CONVERTERS("Power"),
    ALL_FORMULAS("Formulas"),
    DICTIONARY("Dictionary")
}

@Composable
fun CalculatorsScreen(
    initialTab: CalcWorkbenchTab = CalcWorkbenchTab.BESS_CALCULATOR,
    onOpenBessTemplate: (CircuitProject) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "Engineering Tools",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        ScrollableTabRow(
            selectedTabIndex = activeTab.ordinal,
            edgePadding = 4.dp
        ) {
            CalcWorkbenchTab.entries.forEach { tab ->
                Tab(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    text = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("calc_tab_${tab.name.lowercase()}")
                )
            }
        }

        when (activeTab) {
            CalcWorkbenchTab.BESS_CALCULATOR -> BessCalculatorPane(
                onOpenBessTemplate = onOpenBessTemplate,
                modifier = Modifier.weight(1f)
            )
            CalcWorkbenchTab.SOLAR_ROI -> SolarRoiCalculatorPane(
                onOpenSolarTemplate = onOpenBessTemplate,
                modifier = Modifier.weight(1f)
            )
            CalcWorkbenchTab.LOAD_CALCULATOR -> LoadCalculatorPane(Modifier.weight(1f))
            CalcWorkbenchTab.ELECTRICAL_CONVERTERS -> FormulaCalculatorsPane(
                fixedCategory = "Electrical Conversions",
                searchHint = "Search Amps to kW, kVA, VA, Volts, Watts, eV, Joules, mAh...",
                modifier = Modifier.weight(1f)
            )
            CalcWorkbenchTab.UNIT_CONVERTERS -> UnitConvertersPane(Modifier.weight(1f))
            CalcWorkbenchTab.POWER_CONVERTERS -> FormulaCalculatorsPane(
                fixedCategory = "Power Electronics",
                searchHint = "Search Buck, Boost, LLC, DAB, SVPWM, PFC, VFD...",
                modifier = Modifier.weight(1f)
            )
            CalcWorkbenchTab.ALL_FORMULAS -> FormulaCalculatorsPane(
                fixedCategory = null,
                searchHint = "Search Ohm, Divider, Power Factor, Amps to kW, BESS, Solar...",
                modifier = Modifier.weight(1f)
            )
            CalcWorkbenchTab.DICTIONARY -> DictionaryPane(Modifier.weight(1f))
        }
    }
}

private enum class SpecialConverterMode(val id: String, val label: String) {
    WIRE_GAUGE("special_wire_gauge", "Wire Gauge (AWG/mm²)"),
    AC_WAVEFORM("special_ac_wave", "AC RMS / Peak / Avg")
}

@Composable
private fun UnitConvertersPane(modifier: Modifier = Modifier) {
    val labColors = LocalLabColors.current
    var categoryFilter by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf(ElectricalUnitConverters.categories.first().id) }
    var inputText by remember { mutableStateOf("1") }

    val matchingCategories = remember(categoryFilter) {
        if (categoryFilter.isBlank()) ElectricalUnitConverters.categories
        else ElectricalUnitConverters.categories.filter {
            it.title.contains(categoryFilter, ignoreCase = true) ||
                it.description.contains(categoryFilter, ignoreCase = true) ||
                it.units.any { u -> u.symbol.contains(categoryFilter, ignoreCase = true) || u.name.contains(categoryFilter, ignoreCase = true) }
        }
    }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = categoryFilter,
            onValueChange = { categoryFilter = it },
            placeholder = { Text("Filter units: Voltage, Power, Tesla, AWG, RMS, dBm...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("unit_converter_search_input")
        )

        // Category + Special Mode chips
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SpecialConverterMode.entries.forEach { sp ->
                if (categoryFilter.isBlank() || sp.label.contains(categoryFilter, ignoreCase = true)) {
                    FilterChip(
                        selected = selectedCategoryId == sp.id,
                        onClick = { selectedCategoryId = sp.id },
                        label = { Text(sp.label) },
                        modifier = Modifier.testTag("unit_chip_${sp.id}")
                    )
                }
            }
            matchingCategories.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryId == cat.id,
                    onClick = { selectedCategoryId = cat.id },
                    label = { Text(cat.title) },
                    modifier = Modifier.testTag("unit_chip_${cat.id}")
                )
            }
        }

        when (selectedCategoryId) {
            SpecialConverterMode.WIRE_GAUGE.id -> WireGaugeConverterCard(Modifier.weight(1f))
            SpecialConverterMode.AC_WAVEFORM.id -> AcWaveformConverterCard(Modifier.weight(1f))
            else -> {
                val category = ElectricalUnitConverters.categories.firstOrNull { it.id == selectedCategoryId }
                    ?: ElectricalUnitConverters.categories.first()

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

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    modifier = Modifier.fillMaxWidth().testTag("unit_converter_card")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(category.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                        Column {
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

@Composable
private fun FormulaCalculatorsPane(
    fixedCategory: String?,
    searchHint: String,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember(fixedCategory) { mutableStateOf(fixedCategory ?: "All") }
    val initialCalc = remember(fixedCategory) {
        if (fixedCategory != null) {
            EngineeringCalculators.all.firstOrNull { it.category == fixedCategory } ?: EngineeringCalculators.all.first()
        } else {
            EngineeringCalculators.all.first()
        }
    }
    var activeCalc by remember(fixedCategory) { mutableStateOf(initialCalc) }
    val categories = remember { listOf("All") + EngineeringCalculators.all.map { it.category }.distinct() }

    val filtered = remember(search, selectedCategory, fixedCategory) {
        val effectiveCat = fixedCategory ?: selectedCategory
        EngineeringCalculators.all.filter { c ->
            (effectiveCat == "All" || c.category == effectiveCat) &&
                (search.isBlank() || c.title.contains(search, ignoreCase = true) || c.category.contains(search, ignoreCase = true))
        }
    }

    val inputValues = remember(activeCalc.id) {
        mutableStateMapOf<String, String>().apply {
            activeCalc.inputs.forEach { put(it.key, it.defaultValue.toString()) }
        }
    }

    val numericMap = activeCalc.inputs.associate { f ->
        f.key to (inputValues[f.key]?.toDoubleOrNull() ?: f.defaultValue)
    }
    val output = remember(activeCalc.id, numericMap) { activeCalc.compute(numericMap) }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text(searchHint) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("calculator_search_input")
        )

        if (fixedCategory == null) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().testTag("active_calculator_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Calculate, contentDescription = null, tint = labColors.voltagePositive)
                    Column {
                        Text(activeCalc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(output.formula, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, color = labColors.currentFlow)
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeCalc.inputs.chunked(2).forEach { rowFields ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            rowFields.forEach { field ->
                                OutlinedTextField(
                                    value = inputValues[field.key] ?: "",
                                    onValueChange = { inputValues[field.key] = it },
                                    label = { Text("${field.label}${if (field.unit.isNotEmpty()) " (${field.unit})" else ""}") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f).testTag("calc_input_${field.key}")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                Text(
                    output.resultSummary,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    color = labColors.voltagePositive,
                    modifier = Modifier.testTag("calculator_result_text")
                )
                output.steps.forEach { step ->
                    Text("• $step", style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(filtered, key = { it.id }) { spec ->
                val isSelected = spec.id == activeCalc.id
                Card(
                    onClick = { activeCalc = spec },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("calc_item_${spec.id}")
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(spec.title, fontWeight = FontWeight.SemiBold)
                            Text(spec.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSelected) {
                            Text("ACTIVE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
