package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.EngineeringCalculatorSpec
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun ToolsPageSwitcher(
    isConvertersPage: Boolean,
    onSelectCalculators: () -> Unit,
    onSelectConverters: () -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = !isConvertersPage,
            onClick = { if (isConvertersPage) onSelectCalculators() },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {
                Icon(
                    Icons.Default.Calculate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.testTag("switch_to_calculators_btn")
        ) {
            Text("Calculators", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        SegmentedButton(
            selected = isConvertersPage,
            onClick = { if (!isConvertersPage) onSelectConverters() },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.testTag("switch_to_converters_btn")
        ) {
            Text("Converters", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun SingleToolHeaderBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    backTestTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilledTonalIconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(backTestTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to grid"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun EngineeringGridCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isFeatured: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isFeatured) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isFeatured) 1.5.dp else 1.dp,
            color = if (isFeatured) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 132.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SingleFormulaCalculatorView(
    spec: EngineeringCalculatorSpec,
    currency: AppCurrency = AppCurrency.BDT,
    onSetCurrency: (AppCurrency) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val supportsCurrency = spec.id in setOf("solar_roi", "electricity_cost", "energy_cost_calc")
    var activeCurrency by remember(spec.id, currency) { mutableStateOf(currency) }

    val inputValues = remember(spec.id) {
        mutableStateMapOf<String, String>().apply {
            spec.inputs.forEach { f ->
                val initial = when {
                    supportsCurrency && f.key == "rate" -> formatDefaultInput(currency.defaultTariffPerKwh)
                    supportsCurrency && f.key == "importRate" -> formatDefaultInput(currency.defaultTariffPerKwh)
                    supportsCurrency && f.key == "exportRate" -> formatDefaultInput(currency.defaultExportTariffPerKwh)
                    supportsCurrency && f.key == "installCost" -> formatDefaultInput(10.0 * currency.defaultSolarCostPerKw)
                    else -> formatDefaultInput(f.defaultValue)
                }
                put(f.key, initial)
            }
        }
    }

    val numericMap = buildMap<String, Double> {
        spec.inputs.forEach { f ->
            put(f.key, inputValues[f.key]?.toDoubleOrNull() ?: f.defaultValue)
        }
        if (supportsCurrency) {
            put("currencyOrdinal", activeCurrency.ordinal.toDouble())
        }
    }
    val output = remember(spec.id, numericMap) { spec.compute(numericMap) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Formula Reference Banner
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().testTag("active_calculator_card")
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Functions,
                            contentDescription = null,
                            tint = labColors.currentFlow
                        )
                        Text(
                            text = "Governing Formula",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = {
                            spec.inputs.forEach { inputValues[it.key] = formatDefaultInput(it.defaultValue) }
                        },
                        modifier = Modifier.testTag("reset_defaults_btn")
                    ) {
                        Text("Reset")
                    }
                }
                Text(
                    text = output.formula,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.bodyMedium,
                    color = labColors.currentFlow
                )
            }
        }

        // Inputs Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Parameters",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (supportsCurrency) {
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
                                    if (inputValues.containsKey("rate")) {
                                        inputValues["rate"] = formatDefaultInput(cur.defaultTariffPerKwh)
                                    }
                                    if (inputValues.containsKey("importRate")) {
                                        inputValues["importRate"] = formatDefaultInput(cur.defaultTariffPerKwh)
                                    }
                                    if (inputValues.containsKey("exportRate")) {
                                        inputValues["exportRate"] = formatDefaultInput(cur.defaultExportTariffPerKwh)
                                    }
                                    if (inputValues.containsKey("installCost")) {
                                        val kw = inputValues["systemKw"]?.toDoubleOrNull() ?: 10.0
                                        inputValues["installCost"] = formatDefaultInput(kw * cur.defaultSolarCostPerKw)
                                    }
                                    onSetCurrency(cur)
                                },
                                label = { Text(cur.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("formula_currency_${cur.code.lowercase()}")
                            )
                        }
                    }
                }
                spec.inputs.chunked(2).forEach { rowFields ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowFields.forEach { field ->
                            val displayUnit = if (supportsCurrency) {
                                field.unit.replace("৳", activeCurrency.unitSymbol)
                            } else {
                                field.unit
                            }
                            OutlinedTextField(
                                value = inputValues[field.key] ?: "",
                                onValueChange = { inputValues[field.key] = it },
                                label = {
                                    Text(
                                        "${field.label}${if (displayUnit.isNotEmpty()) " ($displayUnit)" else ""}",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("calc_input_${field.key}")
                            )
                        }
                        if (rowFields.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Result Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, labColors.voltagePositive.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "CALCULATED OUTPUT",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = output.resultSummary,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = labColors.voltagePositive,
                    modifier = Modifier.testTag("calculator_result_text")
                )
                if (output.steps.isNotEmpty()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Step-by-Step Breakdown",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    output.steps.forEach { step ->
                        Text(
                            text = "• $step",
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
            }
        }
    }
}

private fun formatDefaultInput(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
