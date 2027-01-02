package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.domain.calculators.*
import com.example.domain.model.AppCurrency
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val SOLAR_ROI_LAB_KEY = "solar_roi_lab"

@Composable
fun SolarRoiCalculatorPane(
    onOpenSolarTemplate: (CircuitProject) -> Unit = {},
    currency: AppCurrency = AppCurrency.BDT,
    onSelectCurrency: (AppCurrency) -> Unit = {},
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == SOLAR_ROI_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var activeCurrency by remember(currency) { mutableStateOf(currency) }
    var topology by remember { mutableStateOf(SolarSystemTopology.ON_GRID) }
    var kwText by remember { mutableStateOf("10") }
    var pshText by remember { mutableStateOf("4.8") }
    var prText by remember { mutableStateOf("80") }
    var costText by remember { mutableStateOf((10.0 * currency.defaultSolarCostPerKw).toInt().toString()) }
    var importRateText by remember { mutableStateOf(currency.defaultTariffPerKwh.toString()) }
    var exportRateText by remember { mutableStateOf(currency.defaultExportTariffPerKwh.toString()) }
    var selfConsumeText by remember { mutableStateOf("45") }
    var degradationText by remember { mutableStateOf("0.5") }
    var omText by remember { mutableStateOf(currency.defaultAnnualOmCost.toInt().toString()) }
    var yearsText by remember { mutableStateOf("25") }
    var handoffBanner by remember { mutableStateOf("") }
    var lastShadePct by remember { mutableStateOf("0.0") }
    var lastCity by remember { mutableStateOf("") }
    var lastPanelModel by remember { mutableStateOf("") }
    var lastInvModel by remember { mutableStateOf("") }
    var lastClientName by remember { mutableStateOf("") }
    var lastSiteLocation by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        val badges = mutableListOf<String>()
        initialPrefill["clientName"]?.takeIf { it.isNotBlank() }?.let { lastClientName = it; badges += it }
        initialPrefill["siteLocation"]?.takeIf { it.isNotBlank() }?.let { lastSiteLocation = it }
        initialPrefill["arrayKw"]?.let { kw ->
            kwText = kw
            badges += "${kw} kWp"
            kw.toDoubleOrNull()?.let { k ->
                val topoFactor = topology.defaultCostPerKw / SolarSystemTopology.ON_GRID.defaultCostPerKw
                costText = (k * activeCurrency.defaultSolarCostPerKw * topoFactor).toInt().toString()
            }
        }
        initialPrefill["installCost"]?.let { costText = it; badges += "BOQ cost" }
        initialPrefill["psh"]?.let { pshText = it; badges += "PSH $it" }
        initialPrefill["city"]?.let { lastCity = it; badges += it }
        initialPrefill["panelModel"]?.let { lastPanelModel = it; badges += it }
        initialPrefill["invModel"]?.let { lastInvModel = it }
        initialPrefill["prPct"]?.let { prText = it }
        initialPrefill["shadeLossPct"]?.toDoubleOrNull()?.let { shade ->
            lastShadePct = String.format(java.util.Locale.US, "%.1f", shade)
            val basePr = initialPrefill["prPct"]?.toDoubleOrNull() ?: 80.0
            val deratedPr = (basePr * (1.0 - shade.coerceIn(0.0, 60.0) / 100.0)).coerceIn(40.0, 95.0)
            prText = String.format(java.util.Locale.US, "%.1f", deratedPr)
            badges += "Shade ${lastShadePct}% (PR ${prText}%)"
        }
        if (badges.isNotEmpty()) {
            handoffBanner = "Applied: ${badges.joinToString(" · ")}"
        }
    }

    fun applyCurrencyDefaults(newCurrency: AppCurrency) {
        val kw = kwText.toDoubleOrNull() ?: 10.0
        val topoFactor = topology.defaultCostPerKw / SolarSystemTopology.ON_GRID.defaultCostPerKw
        activeCurrency = newCurrency
        costText = (kw * newCurrency.defaultSolarCostPerKw * topoFactor).toInt().toString()
        importRateText = newCurrency.defaultTariffPerKwh.toString()
        exportRateText = if (topology.defaultExportEnabled) newCurrency.defaultExportTariffPerKwh.toString() else "0"
        omText = ((kw / 10.0) * newCurrency.defaultAnnualOmCost).toInt().coerceAtLeast(10).toString()
        onSelectCurrency(newCurrency)
    }

    fun applyPreset(preset: SolarRoiPreset) {
        val p = preset.input
        val capexScale = activeCurrency.defaultSolarCostPerKw / AppCurrency.BDT.defaultSolarCostPerKw
        val tariffScale = activeCurrency.defaultTariffPerKwh / AppCurrency.BDT.defaultTariffPerKwh
        val omScale = activeCurrency.defaultAnnualOmCost / AppCurrency.BDT.defaultAnnualOmCost
        topology = p.topology
        kwText = p.systemKw.toInt().toString()
        pshText = p.peakSunHours.toString()
        prText = p.performanceRatioPct.toInt().toString()
        costText = (p.totalInstallCost * capexScale).toInt().toString()
        importRateText = String.format(java.util.Locale.US, "%.2f", p.importTariffPerKwh * tariffScale).trimEnd('0').trimEnd('.')
        exportRateText = if (p.exportTariffPerKwh > 0.0) {
            String.format(java.util.Locale.US, "%.2f", p.exportTariffPerKwh * tariffScale).trimEnd('0').trimEnd('.')
        } else "0"
        selfConsumeText = p.selfConsumePct.toInt().toString()
        degradationText = p.annualDegradationPct.toString()
        omText = (p.annualOmCost * omScale).toInt().toString()
        yearsText = p.lifespanYears.toString()
    }

    val input = remember(
        topology, kwText, pshText, prText, costText,
        importRateText, exportRateText, selfConsumeText, degradationText, omText, yearsText
    ) {
        SolarRoiInput(
            topology = topology,
            systemKw = kwText.toDoubleOrNull() ?: 10.0,
            peakSunHours = pshText.toDoubleOrNull() ?: 4.8,
            performanceRatioPct = prText.toDoubleOrNull() ?: 80.0,
            totalInstallCost = costText.toDoubleOrNull() ?: 850000.0,
            importTariffPerKwh = importRateText.toDoubleOrNull() ?: activeCurrency.defaultTariffPerKwh,
            exportTariffPerKwh = exportRateText.toDoubleOrNull() ?: activeCurrency.defaultExportTariffPerKwh,
            selfConsumePct = selfConsumeText.toDoubleOrNull() ?: 45.0,
            annualDegradationPct = degradationText.toDoubleOrNull() ?: 0.5,
            annualOmCost = omText.toDoubleOrNull() ?: activeCurrency.defaultAnnualOmCost,
            lifespanYears = (yearsText.toIntOrNull() ?: 25).coerceIn(1, 40)
        )
    }

    val result = remember(input) { SolarRoiCalculatorEngine.calculate(input) }
    val milestoneRows = remember(result) {
        result.cashFlowRows.filter { it.year in setOf(1, 3, 5, 10, 15, 20, input.lifespanYears) }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth().testTag("solar_roi_summary_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Solar PV ROI & Net-Metering Financial Calculator",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    saveName = "Solar ${kwText}kWp ${topology.label}"
                                    showSaveDialog = true
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("solar_save_preset_btn")
                            ) {
                                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save custom solar ROI preset", tint = MaterialTheme.colorScheme.primary)
                            }
                            CopyIconButton(
                                textToCopy = "Solar PV ${kwText} kWp (${topology.label}, ${activeCurrency.code}): Payback=${String.format("%.1f", result.paybackYears)} yrs, ${input.lifespanYears}-Yr ROI=${String.format("%.0f", result.roiPercent)}%, Net Profit=${activeCurrency.formatSigned(result.lifetimeNetProfit)}, Gen=${String.format("%,.0f", result.year1GenerationKwh)} kWh/yr, CO2=${String.format("%.1f", result.co2OffsetTonsYear)} t/yr",
                                contentDescription = "Copy solar ROI summary",
                                testTag = "copy_solar_result_btn"
                            )
                        }
                    }

                    if (handoffBanner.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = labColors.logicHigh.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth().testTag("solar_roi_handoff_banner")
                        ) {
                            Text(
                                handoffBanner,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = labColors.logicHigh,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Currency:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AppCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = activeCurrency == cur,
                                onClick = { applyCurrencyDefaults(cur) },
                                label = { Text(cur.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("solar_currency_${cur.code.lowercase()}")
                            )
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SolarRoiCalculatorEngine.presets.forEach { preset ->
                            FilterChip(
                                selected = topology == preset.input.topology &&
                                    (kwText.toDoubleOrNull() ?: 0.0) == preset.input.systemKw,
                                onClick = { applyPreset(preset) },
                                label = { Text(preset.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("solar_preset_${preset.id}")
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
                                        if (parts.size >= 11) {
                                            topology = SolarSystemTopology.entries.firstOrNull { it.name == parts[0] } ?: SolarSystemTopology.ON_GRID
                                            kwText = parts[1]; pshText = parts[2]; prText = parts[3]
                                            costText = parts[4]; importRateText = parts[5]; exportRateText = parts[6]
                                            selfConsumeText = parts[7]; degradationText = parts[8]; omText = parts[9]; yearsText = parts[10]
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
                        SolarSystemTopology.entries.forEach { topo ->
                            FilterChip(
                                selected = topology == topo,
                                onClick = {
                                    topology = topo
                                    val kw = kwText.toDoubleOrNull() ?: 10.0
                                    val topoFactor = topo.defaultCostPerKw / SolarSystemTopology.ON_GRID.defaultCostPerKw
                                    costText = (kw * activeCurrency.defaultSolarCostPerKw * topoFactor).toInt().toString()
                                    selfConsumeText = topo.defaultSelfConsumePct.toInt().toString()
                                    if (!topo.defaultExportEnabled) exportRateText = "0"
                                },
                                label = { Text(topo.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("solar_topo_${topo.name.lowercase()}")
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarKpiCard(
                            label = "Payback Period",
                            value = "${String.format("%.1f", result.paybackYears)} yrs",
                            sub = result.breakEvenYear?.let { "Break-even Yr $it" } ?: "Beyond ${input.lifespanYears} yrs",
                            color = labColors.voltagePositive,
                            modifier = Modifier.weight(1f)
                        )
                        SolarKpiCard(
                            label = "${input.lifespanYears}-Yr ROI & Profit",
                            value = "${String.format("%.0f", result.roiPercent)}%",
                            sub = "Net ${activeCurrency.formatSigned(result.lifetimeNetProfit)}",
                            color = labColors.currentFlow,
                            modifier = Modifier.weight(1f).testTag("solar_roi_profit_card")
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarKpiCard(
                            label = "Year-1 Generation",
                            value = "${String.format("%,.0f", result.year1GenerationKwh)} kWh",
                            sub = "${String.format("%.1f", result.dailyAvgGenerationKwh)} kWh/d • ${activeCurrency.formatAmount(result.monthlyAvgSavings)}/mo",
                            color = Color(0xFFFACC15),
                            modifier = Modifier.weight(1f)
                        )
                        SolarKpiCard(
                            label = "LCOE & CO₂ Offset",
                            value = activeCurrency.formatPerKwh(result.lcoePerKwh),
                            sub = "${String.format("%.1f", result.co2OffsetTonsYear)} t CO₂/yr",
                            color = labColors.traceChannels[2],
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Ready Circuit Template Launchers
                    Text(
                        "Open Ready Schematic Template",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onOpenSolarTemplate(CircuitTemplates.solarOnGridSystem()) },
                            modifier = Modifier.weight(1f).testTag("open_ongrid_tpl_btn")
                        ) {
                            Text("On-Grid", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { onOpenSolarTemplate(CircuitTemplates.solarOffGridSystem()) },
                            modifier = Modifier.weight(1f).testTag("open_offgrid_tpl_btn")
                        ) {
                            Text("Off-Grid", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { onOpenSolarTemplate(CircuitTemplates.solarHybridSystem()) },
                            modifier = Modifier.weight(1f).testTag("open_hybrid_tpl_btn")
                        ) {
                            Text("Hybrid PV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = { onOpenSolarTemplate(CircuitTemplates.solarNetMeteringDiagram()) },
                            modifier = Modifier.weight(1f).testTag("open_net_metering_tpl_btn")
                        ) {
                            Text("Net Metering", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onHandoffToLab(
                                    "mppt_lab",
                                    mapOf("tab" to "CLIPPING_LOSS", "arrayKw" to kwText)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("solar_roi_open_mppt_btn")
                        ) {
                            Icon(Icons.Default.SolarPower, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("MPPT Suite", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                onHandoffToLab(
                                    "solar_boq_lab",
                                    buildMap {
                                        put("arrayKw", kwText)
                                        put("psh", pshText)
                                        put("shadeLossPct", lastShadePct)
                                        if (lastClientName.isNotBlank()) put("clientName", lastClientName)
                                        if (lastSiteLocation.isNotBlank()) put("siteLocation", lastSiteLocation)
                                        if (lastCity.isNotBlank()) put("city", lastCity)
                                        if (lastPanelModel.isNotBlank()) put("panelModel", lastPanelModel)
                                        if (lastInvModel.isNotBlank()) put("invModel", lastInvModel)
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("solar_roi_open_boq_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("BOQ & PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Inputs Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("System & Tariff Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarNumField("Solar Array (kWp)", kwText, { kwText = it }, Modifier.weight(1f).testTag("solar_kw_input"))
                        SolarNumField("System Cost (${activeCurrency.shortLabel})", costText, { costText = it }, Modifier.weight(1f).testTag("solar_cost_input"))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarNumField("Peak Sun (h/day)", pshText, { pshText = it }, Modifier.weight(1f))
                        SolarNumField("Perf. Ratio (%)", prText, { prText = it }, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarNumField("Grid Import (${activeCurrency.unitSymbol}/kWh)", importRateText, { importRateText = it }, Modifier.weight(1f))
                        SolarNumField("Net Export (${activeCurrency.unitSymbol}/kWh)", exportRateText, { exportRateText = it }, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarNumField("Self-Use (%)", selfConsumeText, { selfConsumeText = it }, Modifier.weight(1f))
                        SolarNumField("Annual O&M (${activeCurrency.unitSymbol}/yr)", omText, { omText = it }, Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SolarNumField("Degradation (%/yr)", degradationText, { degradationText = it }, Modifier.weight(1f))
                        SolarNumField("Lifespan (Years)", yearsText, { yearsText = it }, Modifier.weight(1f))
                    }
                }
            }
        }

        // Cash Flow Milestone Table
        item {
            Text(
                "Cumulative Cash Flow Milestones",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
        items(milestoneRows, key = { it.year }) { row ->
            val positive = row.cumulativeCashFlow >= 0.0
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Year ${row.year}", fontWeight = FontWeight.Bold)
                        Text(
                            "${String.format("%,.0f", row.generationKwh)} kWh • Save ${activeCurrency.formatAmount(row.netSavings)}/yr",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        activeCurrency.formatSigned(row.cumulativeCashFlow),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (positive) labColors.voltagePositive else MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Solar ROI Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "Solar ${kwText}kWp" }
                val summary = "${kwText}kWp • ${String.format("%.1f", result.paybackYears)}y payback"
                onSavePreset(
                    SOLAR_ROI_LAB_KEY,
                    label,
                    summary,
                    "${topology.name}|$kwText|$pshText|$prText|$costText|$importRateText|$exportRateText|$selfConsumeText|$degradationText|$omText|$yearsText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun SolarKpiCard(
    label: String,
    value: String,
    sub: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                fontFamily = JetBrainsMonoFontFamily,
                color = color,
                maxLines = 1
            )
            Text(
                sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SolarNumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
