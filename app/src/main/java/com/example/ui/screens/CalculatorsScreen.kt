package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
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
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.EngineeringCalculatorSpec
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.LocalLabColors

private sealed class CalculatorGridItem(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val isFeatured: Boolean
) {
    data object BessLab : CalculatorGridItem(
        id = "bess_lab",
        title = "BESS Sizing & PCS",
        category = "System Labs",
        subtitle = "Container, cabinet, xfmr & PV",
        isFeatured = true
    )

    data object SolarRoiLab : CalculatorGridItem(
        id = "solar_roi_lab",
        title = "Solar PV ROI (BDT)",
        category = "System Labs",
        subtitle = "Net metering, payback & CO2",
        isFeatured = true
    )

    data object LoadLab : CalculatorGridItem(
        id = "load_lab",
        title = "Load & Bill Calc (BDT)",
        category = "System Labs",
        subtitle = "Home, factory load & tariff",
        isFeatured = true
    )

    data object ThdSpectrumLab : CalculatorGridItem(
        id = "thd_spectrum_lab",
        title = "THD & Spectrum Analyzer",
        category = "System Labs",
        subtitle = "Harmonics H2-H11, FFT & IEEE 519",
        isFeatured = true
    )

    data object BodePlotLab : CalculatorGridItem(
        id = "bode_plot_lab",
        title = "Bode Frequency Response",
        category = "System Labs",
        subtitle = "Gain (dB), phase (°) & -3 dB cutoff",
        isFeatured = true
    )

    data object PcbGerberLab : CalculatorGridItem(
        id = "pcb_gerber_lab",
        title = "PCB Netlist & Gerber",
        category = "System Labs",
        subtitle = "RS-274X, Drill, KiCad & SPICE fab",
        isFeatured = true
    )

    data object MonteCarloLab : CalculatorGridItem(
        id = "monte_carlo_lab",
        title = "Monte Carlo Tolerance",
        category = "System Labs",
        subtitle = "Yield %, Cpk, σ & sensitivity",
        isFeatured = true
    )

    data class FormulaSpec(val spec: EngineeringCalculatorSpec) : CalculatorGridItem(
        id = spec.id,
        title = spec.title.removeSuffix(" Calculator"),
        category = spec.category,
        subtitle = calculatorSubtitleFor(spec),
        isFeatured = false
    )
}

private fun calculatorSubtitleFor(spec: EngineeringCalculatorSpec): String {
    val inputHint = spec.inputs.take(2).joinToString(", ") {
        if (it.unit.isNotEmpty()) it.unit else it.label
    }
    return "${spec.inputs.size} inputs ($inputHint)"
}

private fun calculatorIconAndColor(
    category: String,
    id: String,
    primary: Color,
    voltage: Color,
    current: Color,
    warning: Color,
    logicHigh: Color
): Pair<ImageVector, Color> = when {
    id == "thd_spectrum_lab" -> Icons.Default.GraphicEq to logicHigh
    id == "bode_plot_lab" -> Icons.Default.Timeline to current
    id == "pcb_gerber_lab" -> Icons.Default.DeveloperBoard to logicHigh
    id == "monte_carlo_lab" -> Icons.Default.BarChart to warning
    id == "bess_lab" || id.startsWith("bess") -> Icons.Default.BatteryChargingFull to voltage
    id == "solar_roi_lab" || id.contains("solar") || id == "mppt_sizing" -> Icons.Default.WbSunny to warning
    id == "load_lab" || category == "Cost & Efficiency" -> Icons.AutoMirrored.Filled.ReceiptLong to current
    category == "DC & Basics" -> Icons.Default.ElectricBolt to voltage
    category == "AC & Magnetics" -> Icons.Default.Waves to logicHigh
    category == "Power Systems" -> Icons.Default.Power to primary
    category == "Protection & Wiring" -> Icons.Default.Shield to warning
    category == "Energy & Renewables" -> Icons.Default.SolarPower to voltage
    category == "Power Electronics" -> Icons.Default.Transform to current
    category == "Machines & Power" -> Icons.Default.PrecisionManufacturing to primary
    category == "RF & Signals" -> Icons.Default.GraphicEq to logicHigh
    else -> Icons.Default.Calculate to primary
}

@Composable
fun CalculatorsScreen(
    onOpenBessTemplate: (CircuitProject) -> Unit = {},
    onSwitchToConverters: () -> Unit = {},
    activeSimResult: com.example.simulation.SimulationResult? = null,
    activeProject: CircuitProject = CircuitTemplates.rcLowPassFilter(),
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val primaryColor = MaterialTheme.colorScheme.primary

    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("All") }

    val allItems = remember {
        val labs = listOf(
            CalculatorGridItem.ThdSpectrumLab,
            CalculatorGridItem.BodePlotLab,
            CalculatorGridItem.PcbGerberLab,
            CalculatorGridItem.BessLab,
            CalculatorGridItem.MonteCarloLab,
            CalculatorGridItem.SolarRoiLab,
            CalculatorGridItem.LoadLab
        )
        val formulaItems = EngineeringCalculators.all
            .filter { it.category != "Electrical Conversions" }
            .map { CalculatorGridItem.FormulaSpec(it) }
        labs + formulaItems
    }

    val categories = remember(allItems) {
        listOf("All") + allItems.map { it.category }.distinct()
    }

    val filtered = remember(allItems, search, selectedCategory) {
        allItems.filter { item ->
            (selectedCategory == "All" || item.category == selectedCategory) &&
                (search.isBlank() ||
                    item.title.contains(search, ignoreCase = true) ||
                    item.category.contains(search, ignoreCase = true) ||
                    item.subtitle.contains(search, ignoreCase = true))
        }
    }

    val selectedItem = remember(allItems, selectedId) {
        selectedId?.let { id -> allItems.firstOrNull { it.id == id } }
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Calculators",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${allItems.size} engineering calculators • Tap one to open",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ToolsPageSwitcher(
                isConvertersPage = false,
                onSelectCalculators = {},
                onSelectConverters = onSwitchToConverters
            )

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search BESS, Solar ROI, Ohm's Law, Buck, Motor...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (search.isNotEmpty()) {
                        IconButton(onClick = { search = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("calculator_search_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("calc_cat_chip_$cat")
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No calculators match \"$search\"",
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
                        modifier = Modifier.fillMaxSize().testTag("calculators_grid")
                    ) {
                    items(filtered, key = { it.id }) { item ->
                        val (icon, accent) = calculatorIconAndColor(
                            category = item.category,
                            id = item.id,
                            primary = primaryColor,
                            voltage = labColors.voltagePositive,
                            current = labColors.currentFlow,
                            warning = labColors.warningColor,
                            logicHigh = labColors.logicHigh
                        )
                        EngineeringGridCard(
                            title = item.title,
                            badge = item.category,
                            subtitle = item.subtitle,
                            icon = icon,
                            accentColor = accent,
                            isFeatured = item.isFeatured,
                            onClick = { selectedId = item.id },
                            modifier = Modifier.testTag("calc_grid_card_${item.id}")
                        )
                    }
                }
                }
            }
        } else {
            SingleToolHeaderBar(
                title = when (selectedItem) {
                    is CalculatorGridItem.FormulaSpec -> selectedItem.spec.title
                    else -> selectedItem.title
                },
                subtitle = selectedItem.category,
                onBack = { selectedId = null },
                backTestTag = "calc_detail_back_btn"
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (selectedItem) {
                is CalculatorGridItem.ThdSpectrumLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    ThdSpectrumAnalyzerPane(
                        activeSimResult = activeSimResult,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BodePlotLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    BodePlotAnalyzerPane(
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.PcbGerberLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    PcbGerberGeneratorPane(
                        activeProject = activeProject,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.MonteCarloLab -> Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().testTag("active_calculator_card")
                ) {
                    MonteCarloAnalyzerPane(
                        activeProject = activeProject,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CalculatorGridItem.BessLab -> BessCalculatorPane(
                    onOpenBessTemplate = onOpenBessTemplate,
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.SolarRoiLab -> SolarRoiCalculatorPane(
                    onOpenSolarTemplate = onOpenBessTemplate,
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.LoadLab -> LoadCalculatorPane(
                    modifier = Modifier.weight(1f)
                )
                is CalculatorGridItem.FormulaSpec -> SingleFormulaCalculatorView(
                    spec = selectedItem.spec,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
