package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.domain.calculators.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class ConverterGroupFilter(val label: String) {
    ALL("All"),
    DATA_NETWORK("Data & Network"),
    COMPUTING("Computing & Base"),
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

    data object AsciiEncoding : ConverterGridItem(
        id = "special_ascii_text",
        title = "ASCII / Hex / Binary / Base64",
        badge = "Encoding",
        subtitle = "Bidirectional text & byte codec",
        group = ConverterGroupFilter.COMPUTING,
        isFeatured = true
    )

    data object NumberBaseIeee : ConverterGridItem(
        id = "special_number_base",
        title = "Number Base & IEEE 754",
        badge = "Radix / ALU",
        subtitle = "BIN, OCT, DEC, HEX & Float32",
        group = ConverterGroupFilter.COMPUTING,
        isFeatured = true
    )

    data object Ipv4CidrConv : ConverterGridItem(
        id = "special_ip_cidr",
        title = "IPv4 / CIDR & Binary Mask",
        badge = "Networking",
        subtitle = "IPv4 ↔ binary, hex & uint32",
        group = ConverterGroupFilter.DATA_NETWORK,
        isFeatured = true
    )

    data class SiUnitCategory(val category: UnitCategorySpec) : ConverterGridItem(
        id = "unit_${category.id}",
        title = category.title,
        badge = "${category.units.size} units",
        subtitle = category.description,
        group = when (category.id) {
            "data_storage_dec", "data_storage_bin", "network_bandwidth", "data_rate_packets" -> ConverterGroupFilter.DATA_NETWORK
            "compute_time", "clock_rate" -> ConverterGroupFilter.COMPUTING
            else -> ConverterGroupFilter.SI_UNITS
        }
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
    ConverterGridItem.AsciiEncoding -> Icons.Default.Code to logicHigh
    ConverterGridItem.NumberBaseIeee -> Icons.Default.DataObject to primary
    ConverterGridItem.Ipv4CidrConv -> Icons.Default.Hub to current
    is ConverterGridItem.SiUnitCategory -> when (item.group) {
        ConverterGroupFilter.DATA_NETWORK -> Icons.Default.Lan to current
        ConverterGroupFilter.COMPUTING -> Icons.Default.Memory to logicHigh
        else -> Icons.Default.Straighten to primary
    }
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
    favoriteToolKeys: List<String> = emptyList(),
    onToggleFavoriteTool: (String) -> Unit = {},
    onRecordRecentTool: (String, String) -> Unit = { _, _ -> },
    initialToolId: String? = null,
    onInitialToolConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedGroup by rememberSaveable { mutableStateOf(ConverterGroupFilter.ALL) }

    LaunchedEffect(initialToolId) {
        if (!initialToolId.isNullOrBlank()) {
            selectedId = initialToolId
            onInitialToolConsumed()
        }
    }

    val allConverters = remember {
        val electricalConversions = ElectricalConversionCalculators.all
            .filter { it.category == "Electrical Conversions" }
            .map { spec ->
                ConverterGridItem.FormulaConv(spec, classifyFormulaConverterGroup(spec))
            }
        val special = listOf(
            ConverterGridItem.Ipv4CidrConv,
            ConverterGridItem.NumberBaseIeee,
            ConverterGridItem.AsciiEncoding,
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

    LaunchedEffect(selectedItem?.id) {
        selectedItem?.let { item ->
            onRecordRecentTool("conv:${item.id}", item.title)
        }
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
                placeholder = { Text("Search Mbps, GB, GiB, Hex, Base64, IPv4, kW, AWG...") },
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
                            isFavorite = "conv:${item.id}" in favoriteToolKeys,
                            onClick = { selectedId = item.id },
                            modifier = Modifier.testTag("conv_grid_card_${item.id}")
                        )
                    }
                }
                }
            }
        } else {
            val context = LocalContext.current
            var showFormulaDialog by remember(selectedItem.id) { mutableStateOf(false) }
            var showInfoDialog by remember(selectedItem.id) { mutableStateOf(false) }
            var liveRows by remember(selectedItem.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
            var liveFormula by remember(selectedItem.id) { mutableStateOf("") }
            val activeTitle = when (selectedItem) {
                is ConverterGridItem.FormulaConv -> selectedItem.spec.title
                else -> selectedItem.title
            }

            val toolKey = "conv:${selectedItem.id}"
            SingleToolHeaderBar(
                title = activeTitle,
                subtitle = selectedItem.group.label,
                onBack = { selectedId = null },
                backTestTag = "conv_detail_back_btn",
                isFavorite = toolKey in favoriteToolKeys,
                onToggleFavorite = { onToggleFavoriteTool(toolKey) },
                onShowFormula = { showFormulaDialog = true },
                onShowInfo = { showInfoDialog = true },
                onShareReport = {
                    val formulaText = liveFormula.ifBlank {
                        when (selectedItem) {
                            is ConverterGridItem.FormulaConv -> {
                                val defaults = selectedItem.spec.inputs.associate { it.key to it.defaultValue }
                                selectedItem.spec.compute(defaults).formula
                            }
                            is ConverterGridItem.SiUnitCategory ->
                                "Units: ${selectedItem.category.units.joinToString(", ") { it.symbol }}"
                            is ConverterGridItem.WireGauge ->
                                "d(mm) = 0.127 · 92^((36 - AWG) / 39)"
                            is ConverterGridItem.AcWaveform ->
                                "Vrms = Vp / √2  |  Vavg = 2·Vp / π  |  Vpp = 2·Vp"
                            is ConverterGridItem.AsciiEncoding ->
                                "UTF-8 Bytes ↔ Hex (Base 16) ↔ Binary (Base 2) ↔ Base64"
                            is ConverterGridItem.NumberBaseIeee ->
                                "DEC ↔ HEX ↔ BIN ↔ OCT  |  IEEE 754: (-1)^S × 1.M × 2^(E-127)"
                            is ConverterGridItem.Ipv4CidrConv ->
                                "IPv4 = A·2²⁴ + B·2¹⁶ + C·2⁸ + D  |  Mask = 0xFFFFFFFF << (32-CIDR)"
                        }
                    }
                    LabReportExporter.shareLabPdf(
                        context = context,
                        payload = LabReportPayload(
                            id = selectedItem.id,
                            title = activeTitle,
                            category = selectedItem.group.label,
                            subtitle = selectedItem.subtitle,
                            formula = formulaText,
                            notes = "Reference conversion sheet exported from Perfect Simulator Converters.",
                            keyValues = liveRows.ifEmpty {
                                listOf(
                                    "Group" to selectedItem.group.label,
                                    "Tool ID" to selectedItem.id
                                )
                            }
                        )
                    )
                }
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (selectedItem) {
                is ConverterGridItem.FormulaConv -> SingleFormulaCalculatorView(
                    spec = selectedItem.spec,
                    currency = currency,
                    onSetCurrency = onSetCurrency,
                    showFormulaDialog = showFormulaDialog,
                    onDismissFormulaDialog = { showFormulaDialog = false },
                    showInfoDialog = showInfoDialog,
                    onDismissInfoDialog = { showInfoDialog = false },
                    onReportSnapshot = { rows, formula ->
                        liveRows = rows
                        liveFormula = formula
                    },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.WireGauge -> WireGaugeConverterCard(
                    showFormulaDialog = showFormulaDialog,
                    onDismissFormulaDialog = { showFormulaDialog = false },
                    showInfoDialog = showInfoDialog,
                    onDismissInfoDialog = { showInfoDialog = false },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.AcWaveform -> AcWaveformConverterCard(
                    showFormulaDialog = showFormulaDialog,
                    onDismissFormulaDialog = { showFormulaDialog = false },
                    showInfoDialog = showInfoDialog,
                    onDismissInfoDialog = { showInfoDialog = false },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.AsciiEncoding -> AsciiTextEncodingConverterPane(
                    onReportSnapshot = { rows -> liveRows = rows },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.NumberBaseIeee -> CseBaseBitwisePane(
                    onReportSnapshot = { rows, formula ->
                        liveRows = rows
                        liveFormula = formula
                    },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.Ipv4CidrConv -> Ipv4QuickConverterPane(
                    onReportSnapshot = { rows -> liveRows = rows },
                    modifier = Modifier.weight(1f)
                )
                is ConverterGridItem.SiUnitCategory -> SingleUnitCategoryConverterView(
                    category = selectedItem.category,
                    showFormulaDialog = showFormulaDialog,
                    onDismissFormulaDialog = { showFormulaDialog = false },
                    showInfoDialog = showInfoDialog,
                    onDismissInfoDialog = { showInfoDialog = false },
                    onReportSnapshot = { rows -> liveRows = rows },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SingleUnitCategoryConverterView(
    category: UnitCategorySpec,
    showFormulaDialog: Boolean = false,
    onDismissFormulaDialog: () -> Unit = {},
    showInfoDialog: Boolean = false,
    onDismissInfoDialog: () -> Unit = {},
    onReportSnapshot: ((List<Pair<String, String>>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var inputText by remember(category.id) { mutableStateOf("100") }
    var fromUnitId by remember(category.id) { mutableStateOf(category.units.first().id) }
    var resultHighlighted by remember(category.id) { mutableStateOf(false) }

    val parsedVal = inputText.toDoubleOrNull() ?: 0.0
    val allEquivalents = remember(category.id, parsedVal, fromUnitId) {
        category.convertToAll(parsedVal, fromUnitId)
    }
    val fromUnit = category.units.firstOrNull { it.id == fromUnitId } ?: category.units.first()
    val unitOptions = remember(category.id) {
        category.units.map { u -> UnitScaleOption(u.symbol, 1.0, "${u.name} (${u.symbol})") }
    }
    val otherEquivalents = remember(allEquivalents, fromUnit.id) {
        allEquivalents.filter { it.first.id != fromUnit.id }.ifEmpty { allEquivalents }
    }
    val resultLines = remember(otherEquivalents) {
        otherEquivalents.map { (unit, value) ->
            "${ElectricalUnitConverters.formatValue(value)} ${unit.symbol}"
        }
    }

    LaunchedEffect(onReportSnapshot, inputText, fromUnit, resultLines) {
        if (onReportSnapshot != null) {
            val rows = mutableListOf("Input (${fromUnit.name})" to "$inputText ${fromUnit.symbol}")
            otherEquivalents.forEach { (unit, value) ->
                rows.add(unit.name to "${ElectricalUnitConverters.formatValue(value)} ${unit.symbol}")
            }
            onReportSnapshot(rows)
        }
    }

    val runConversion: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        resultHighlighted = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 14.dp)
            .testTag("unit_converter_card"),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SampleUnderlineInputRow(
            label = category.title.substringBefore(" (").trim(),
            value = inputText,
            onValueChange = {
                inputText = it
                resultHighlighted = false
            },
            unitText = fromUnit.symbol,
            unitOptions = unitOptions,
            selectedUnitSymbol = fromUnit.symbol,
            onSelectUnit = { opt ->
                val chosen = category.units.firstOrNull { it.symbol == opt.symbol }
                if (chosen != null) {
                    fromUnitId = chosen.id
                    resultHighlighted = false
                }
            },
            inputTestTag = "unit_value_input",
            unitDropdownTestTag = "unit_from_dropdown",
            onSubmitAction = runConversion
        )

        SampleActionButton(
            text = "CONVERSION",
            onClick = runConversion,
            modifier = Modifier.testTag("unit_convert_btn")
        )

        SampleFramedResultBox(
            lines = resultLines,
            highlighted = resultHighlighted,
            resultTestTag = "unit_converter_result",
            onLineClick = { idx, _ ->
                otherEquivalents.getOrNull(idx)?.let { (clickedUnit, _) ->
                    fromUnitId = clickedUnit.id
                    resultHighlighted = false
                }
            }
        )

        Text(
            text = "Tap the unit selector or any result line to change base unit",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = onDismissFormulaDialog,
            title = { Text("${category.title} Factors") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Base SI unit: ${category.baseUnitSymbol}",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = LocalLabColors.current.currentFlow
                    )
                    HorizontalDivider()
                    category.units.forEach { u ->
                        val oneBaseInUnit = category.convert(1.0, fromUnit.id, u.id)
                        Text(
                            text = "1 ${fromUnit.symbol} = ${ElectricalUnitConverters.formatValue(oneBaseInUnit)} ${u.symbol}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissFormulaDialog) { Text("Close") }
            }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = onDismissInfoDialog,
            title = { Text(category.title) },
            text = { Text(category.description, style = MaterialTheme.typography.bodyMedium) },
            dismissButton = {
                TextButton(
                    onClick = {
                        inputText = "100"
                        fromUnitId = category.units.first().id
                        resultHighlighted = false
                        onDismissInfoDialog()
                    }
                ) { Text("Reset") }
            },
            confirmButton = {
                TextButton(onClick = onDismissInfoDialog) { Text("OK") }
            }
        )
    }
}

@Composable
private fun WireGaugeConverterCard(
    showFormulaDialog: Boolean = false,
    onDismissFormulaDialog: () -> Unit = {},
    showInfoDialog: Boolean = false,
    onDismissInfoDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var areaInput by remember { mutableStateOf("4") }
    var selectedUnitSymbol by remember { mutableStateOf("mm²") }
    var showAwgTable by remember { mutableStateOf(false) }
    var resultHighlighted by remember { mutableStateOf(false) }

    val areaUnitOptions = remember {
        listOf(
            UnitScaleOption("mm²", 1.0, "Square mm (mm²)"),
            UnitScaleOption("kcmil", 1.0, "Circular Mil (kcmil)")
        )
    }

    val rawInput = (areaInput.toDoubleOrNull() ?: 4.0).coerceAtLeast(0.01)
    val areaMm2 = if (selectedUnitSymbol == "kcmil") rawInput / 1.973525 else rawInput
    val kcmil = ElectricalUnitConverters.areaMm2ToKcmil(areaMm2)
    val awgEst = ElectricalUnitConverters.areaMm2ToAwgNumeric(areaMm2)
    val cuOhmKm = 17.241 / areaMm2

    val resultLines = listOf(
        "Est. AWG ${String.format("%.1f", awgEst)}",
        "${ElectricalUnitConverters.formatValue(areaMm2)} mm²",
        "${ElectricalUnitConverters.formatValue(kcmil)} kcmil",
        "${ElectricalUnitConverters.formatValue(cuOhmKm)} Ω/km (Cu @ 20°C)"
    )

    val runConversion: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        resultHighlighted = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        SampleUnderlineInputRow(
            label = "Cross-Section",
            value = areaInput,
            onValueChange = {
                areaInput = it
                resultHighlighted = false
            },
            unitText = selectedUnitSymbol,
            unitOptions = areaUnitOptions,
            selectedUnitSymbol = selectedUnitSymbol,
            onSelectUnit = { opt ->
                selectedUnitSymbol = opt.symbol
                resultHighlighted = false
            },
            inputTestTag = "wire_area_input",
            onSubmitAction = runConversion
        )

        SampleActionButton(
            text = "CONVERSION",
            onClick = runConversion
        )

        SampleFramedResultBox(
            lines = resultLines,
            highlighted = resultHighlighted
        )

        TextButton(
            onClick = { showAwgTable = !showAwgTable },
            modifier = Modifier.align(Alignment.CenterHorizontally)
        ) {
            Text(if (showAwgTable) "Hide Standard AWG Table" else "Show Standard AWG Table")
        }

        if (showAwgTable) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ElectricalUnitConverters.wireGaugeTable.forEach { row ->
                    Surface(
                        onClick = {
                            selectedUnitSymbol = "mm²"
                            areaInput = row.areaMm2.toString()
                            resultHighlighted = true
                        },
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(row.awgLabel, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text(
                                "${row.areaMm2} mm² • ${row.ampacity75C} A",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodySmall,
                                color = labColors.voltagePositive
                            )
                            CopyIconButton(
                                textToCopy = "${row.awgLabel}: ${row.areaMm2} mm² (${row.ampacity75C} A)",
                                contentDescription = "Copy ${row.awgLabel}",
                                testTag = "copy_awg_${row.awgLabel.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = onDismissFormulaDialog,
            title = { Text("Wire Gauge Equations") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Area(kcmil) = Area(mm²) × 1.9735", fontFamily = JetBrainsMonoFontFamily)
                    Text("AWG = 36 − 39 · log(Area / 0.012668) / log(92)", fontFamily = JetBrainsMonoFontFamily)
                    Text("R_Cu (20°C) = 17.241 / Area(mm²) Ω/km", fontFamily = JetBrainsMonoFontFamily)
                }
            },
            confirmButton = { TextButton(onClick = onDismissFormulaDialog) { Text("Close") } }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = onDismissInfoDialog,
            title = { Text("Wire Gauge (AWG / mm²)") },
            text = {
                Text(
                    "Converts metric conductor cross-section (mm²) and circular mils (kcmil) to equivalent AWG size and copper DC resistance at 20°C.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        areaInput = "4"
                        selectedUnitSymbol = "mm²"
                        onDismissInfoDialog()
                    }
                ) { Text("Reset") }
            },
            confirmButton = { TextButton(onClick = onDismissInfoDialog) { Text("OK") } }
        )
    }
}

@Composable
private fun AcWaveformConverterCard(
    showFormulaDialog: Boolean = false,
    onDismissFormulaDialog: () -> Unit = {},
    showInfoDialog: Boolean = false,
    onDismissInfoDialog: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    var waveform by remember { mutableStateOf(AcWaveformType.SINE) }
    var inputIsRms by remember { mutableStateOf(true) }
    var vInput by remember { mutableStateOf("230") }
    var resultHighlighted by remember { mutableStateOf(false) }

    val voltageModeOptions = remember {
        listOf(
            UnitScaleOption("Vrms", 1.0, "RMS Voltage (Vrms)"),
            UnitScaleOption("Vpk", 1.0, "Peak Voltage (Vpk)")
        )
    }

    val num = vInput.toDoubleOrNull() ?: 230.0
    val values = remember(num, waveform, inputIsRms) {
        if (inputIsRms) ElectricalUnitConverters.convertAcWaveformFromVrms(num, waveform)
        else ElectricalUnitConverters.convertAcWaveformFromVpeak(num, waveform)
    }
    val resultLines = listOf(
        "${ElectricalUnitConverters.formatValue(values.vRms)} Vrms",
        "${ElectricalUnitConverters.formatValue(values.vPeak)} Vpk",
        "${ElectricalUnitConverters.formatValue(values.vPp)} Vpp",
        "${ElectricalUnitConverters.formatValue(values.vAvgDc)} Vavg",
        "Crest: ${ElectricalUnitConverters.formatValue(values.crestFactor)} | Form: ${ElectricalUnitConverters.formatValue(values.formFactor)}"
    )

    val runConversion: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        resultHighlighted = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Waveform type:",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 4.dp)
            )
            AcWaveformType.entries.forEach { wf ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp)
                        .clickable {
                            waveform = wf
                            resultHighlighted = false
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadioButton(
                        selected = waveform == wf,
                        onClick = {
                            waveform = wf
                            resultHighlighted = false
                        }
                    )
                    Text(wf.label, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        SampleUnderlineInputRow(
            label = "Voltage",
            value = vInput,
            onValueChange = {
                vInput = it
                resultHighlighted = false
            },
            unitText = if (inputIsRms) "Vrms" else "Vpk",
            unitOptions = voltageModeOptions,
            selectedUnitSymbol = if (inputIsRms) "Vrms" else "Vpk",
            onSelectUnit = { opt ->
                inputIsRms = opt.symbol == "Vrms"
                resultHighlighted = false
            },
            inputTestTag = "ac_wave_input",
            onSubmitAction = runConversion
        )

        SampleActionButton(
            text = "CONVERSION",
            onClick = runConversion
        )

        SampleFramedResultBox(
            lines = resultLines,
            highlighted = resultHighlighted
        )
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = onDismissFormulaDialog,
            title = { Text("Waveform Equations (${waveform.label})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Crest Factor = Vpk / Vrms", fontFamily = JetBrainsMonoFontFamily)
                    Text("Form Factor = Vrms / Vavg", fontFamily = JetBrainsMonoFontFamily)
                    Text("Vpp = 2 × Vpk (unipolar rectified = Vpk)", fontFamily = JetBrainsMonoFontFamily)
                }
            },
            confirmButton = { TextButton(onClick = onDismissFormulaDialog) { Text("Close") } }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = onDismissInfoDialog,
            title = { Text("AC RMS / Peak / Avg") },
            text = {
                Text(
                    "Select the waveform shape and enter either RMS or Peak voltage using the inline unit dropdown.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        waveform = AcWaveformType.SINE
                        inputIsRms = true
                        vInput = "230"
                        onDismissInfoDialog()
                    }
                ) { Text("Reset") }
            },
            confirmButton = { TextButton(onClick = onDismissInfoDialog) { Text("OK") } }
        )
    }
}
