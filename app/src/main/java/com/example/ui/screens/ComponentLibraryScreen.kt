package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
    initialQuery: String? = null,
    onInitialQueryConsumed: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var query by remember { mutableStateOf("") }
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            query = initialQuery
            onInitialQueryConsumed()
        }
    }
    var selectedCategory by remember { mutableStateOf<ComponentCategory?>(null) }
    var showCustomCreator by remember { mutableStateOf(false) }

    val totalCount = remember { ComponentLibraryRegistry.getAllComponents().size }
    val results = remember(query, selectedCategory, customPresets) {
        ComponentLibraryRegistry.search(query, selectedCategory)
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    "Part Library ($totalCount)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "Tap any component to place on canvas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = { showCustomCreator = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("open_custom_component_designer")
            ) {
                Icon(Icons.Default.Extension, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Custom", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search resistor, BBT, MOSFET, solar, 555...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("library_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = selectedCategory == null,
                onClick = { selectedCategory = null },
                label = { Text("All", maxLines = 1, softWrap = false) }
            )
            ComponentCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    label = { Text("${cat.code} · ${cat.displayName}", maxLines = 1, softWrap = false) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            if (customPresets.isNotEmpty() && selectedCategory == null && query.isBlank()) {
                item {
                    Text(
                        "Saved Custom Presets",
                        style = MaterialTheme.typography.labelLarge,
                        color = labColors.currentFlow
                    )
                }
                items(customPresets, key = { it.id }) { preset ->
                    Surface(
                        onClick = { onPlaceComponent(preset.baseTypeId, preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(preset.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Preset • ${preset.baseTypeId}", style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Default.AddCircleOutline, contentDescription = "Place Preset")
                        }
                    }
                }
            }

            items(results, key = { it.typeId }) { spec ->
                ComponentSpecRow(spec = spec, onPlace = { onPlaceComponent(spec.typeId, null) })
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
private fun ComponentSpecRow(spec: ComponentSpec, onPlace: () -> Unit) {
    val labColors = LocalLabColors.current
    Surface(
        onClick = onPlace,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().testTag("lib_item_${spec.typeId}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        spec.category.code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = labColors.voltagePositive
                    )
                }
            }

            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        spec.name,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Text(
                        "${spec.pins.size}p",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = labColors.currentFlow
                    )
                }
                Text(
                    "${spec.supportLevel.badge} • ${spec.datasheetSummary.ifBlank { spec.description }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = labColors.voltagePositive,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(
                onClick = onPlace,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    Icons.Default.AddCircleOutline,
                    contentDescription = "Place ${spec.name}",
                    tint = MaterialTheme.colorScheme.primary
                )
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
    val category by remember { mutableStateOf(ComponentCategory.BASIC_ELECTRICAL) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Component") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = prefix, onValueChange = { prefix = it }, label = { Text("RefDes Prefix (X, U, R)") }, singleLine = true)
                OutlinedTextField(value = resistanceStr, onValueChange = { resistanceStr = it }, label = { Text("Impedance (Ω)") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = pinCount == 2, onClick = { pinCount = 2 }, label = { Text("2 Pins") })
                    FilterChip(selected = pinCount == 3, onClick = { pinCount = 3 }, label = { Text("3 Pins") })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onCreate(name, prefix, category, pinCount, resistanceStr.toDoubleOrNull() ?: 100.0)
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
