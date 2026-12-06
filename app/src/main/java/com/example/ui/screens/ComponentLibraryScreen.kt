package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.ComponentCategory
import com.example.domain.model.ComponentSpec
import com.example.domain.model.CustomComponentPreset
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun ComponentLibraryScreen(
    customPresets: List<CustomComponentPreset>,
    onPlaceComponent: (String, CustomComponentPreset?) -> Unit,
    onCreateCustomPlugin: (String, String, ComponentCategory, Int, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ComponentCategory?>(null) }
    var showCustomCreator by remember { mutableStateOf(false) }

    val results = remember(query, selectedCategory, customPresets) {
        ComponentLibraryRegistry.search(query, selectedCategory)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Component Library (${ComponentLibraryRegistry.getAllComponents().size})", style = MaterialTheme.typography.titleLarge)
                Text("Categories A–K • Tap any component to place on schematic", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilledTonalButton(
                onClick = { showCustomCreator = true },
                modifier = Modifier.testTag("open_custom_component_designer")
            ) {
                Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Custom")
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search resistor, MOSFET, IGBT, solar, 555, VFD...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("library_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All (${ComponentLibraryRegistry.getAllComponents().size})") }
            )
            ComponentCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text("${cat.code}. ${cat.displayName}") }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (customPresets.isNotEmpty() && selectedCategory == null && query.isBlank()) {
                item {
                    Text("Saved Custom Presets", style = MaterialTheme.typography.titleMedium, color = labColors.currentFlow)
                }
                items(customPresets, key = { it.id }) { preset ->
                    Card(
                        onClick = { onPlaceComponent(preset.baseTypeId, preset) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(preset.name, fontWeight = FontWeight.Bold)
                                Text("Preset for ${preset.baseTypeId}", style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Default.AddCircle, contentDescription = "Place Preset")
                        }
                    }
                }
            }

            items(results, key = { it.typeId }) { spec ->
                ComponentSpecCard(spec = spec, onPlace = { onPlaceComponent(spec.typeId, null) })
            }
        }
    }

    if (showCustomCreator) {
        CustomComponentDialog(
            onDismiss = { showCustomCreator = false },
            onCreate = { name, prefix, cat, pins, res ->
                onCreateCustomPlugin(name, prefix, cat, pins, res)
                showCustomCreator = false
            }
        )
    }
}

@Composable
private fun ComponentSpecCard(spec: ComponentSpec, onPlace: () -> Unit) {
    val labColors = LocalLabColors.current
    Card(
        onClick = onPlace,
        modifier = Modifier.fillMaxWidth().testTag("lib_item_${spec.typeId}")
    ) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(spec.name, fontWeight = FontWeight.SemiBold)
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            spec.supportLevel.badge,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }
                Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    "${spec.category.code}. ${spec.category.displayName} • ${spec.pins.size} pins • ${spec.datasheetSummary}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.voltagePositive
                )
            }
            IconButton(onClick = onPlace) {
                Icon(Icons.Default.AddCircle, contentDescription = "Place ${spec.name}", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun CustomComponentDialog(
    onDismiss: () -> Unit,
    onCreate: (String, String, ComponentCategory, Int, Double) -> Unit
) {
    var name by remember { mutableStateOf("Custom Sensor Load") }
    var prefix by remember { mutableStateOf("CS") }
    var resistanceStr by remember { mutableStateOf("470") }
    var pinCount by remember { mutableIntStateOf(2) }
    var category by remember { mutableStateOf(ComponentCategory.BASIC_ELECTRICAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Component Designer") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Component Name") }, singleLine = true)
                OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("RefDes Prefix (e.g. X, U, R)") }, singleLine = true)
                OutlinedTextField(value = resistanceStr, onValueChange = { resistanceStr = it }, label = { Text("Equivalent Impedance (Ω)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pinCount == 2, onClick = { pinCount = 2 }, label = { Text("2 Terminals") })
                    FilterChip(selected = pinCount == 3, onClick = { pinCount = 3 }, label = { Text("3 Terminals") })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(name, prefix, category, pinCount, resistanceStr.toDoubleOrNull() ?: 100.0)
            }) { Text("Register & Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
