package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.EngineeringCalculatorSpec
import com.example.domain.calculators.EngineeringCalculators
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun CalculatorsScreen(modifier: Modifier = Modifier) {
    val labColors = LocalLabColors.current
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var activeCalc by remember { mutableStateOf(EngineeringCalculators.all.first()) }
    val categories = remember { listOf("All") + EngineeringCalculators.all.map { it.category }.distinct() }

    val filtered = remember(search, selectedCategory) {
        EngineeringCalculators.all.filter { c ->
            (selectedCategory == "All" || c.category == selectedCategory) &&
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Engineering Calculators (${EngineeringCalculators.all.size})", style = MaterialTheme.typography.titleLarge)

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Search Ohm, 3-phase, cable, solar, buck...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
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
                    label = { Text(cat) }
                )
            }
        }

        // Active Calculator Workspace Card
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

                // Dynamic grid of inputs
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

        // Calculator Selector List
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
