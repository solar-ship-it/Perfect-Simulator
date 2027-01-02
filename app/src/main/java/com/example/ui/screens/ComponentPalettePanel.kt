package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ComponentCategory
import com.example.domain.model.ComponentSpec
import com.example.domain.model.CustomComponentPreset
import com.example.domain.model.SimulationSupportLevel
import com.example.domain.registry.ComponentFamily
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.domain.registry.ComponentSearchFilter
import com.example.domain.registry.ComponentSortMode
import com.example.domain.registry.PinCountFilter
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private val PaletteQuickKeywords = listOf("Resistor", "Capacitor", "Inductor", "MOSFET", "BJT", "OpAmp", "CB", "Solar")
private val CoreFamilies = listOf(
    ComponentFamily.RESISTORS,
    ComponentFamily.CAPACITORS,
    ComponentFamily.INDUCTORS,
    ComponentFamily.TRANSISTORS,
    ComponentFamily.OPAMPS
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickComponentPalettePanel(
    onPlaceComponent: (String) -> Unit,
    modifier: Modifier = Modifier,
    customPresets: List<CustomComponentPreset> = emptyList(),
    onPlacePreset: ((CustomComponentPreset) -> Unit)? = null,
    onClose: (() -> Unit)? = null
) {
    val labColors = LocalLabColors.current
    var filter by remember { mutableStateOf(ComponentSearchFilter()) }
    var filtersExpanded by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var collapsedFamilies by remember { mutableStateOf<Set<ComponentFamily>>(emptySet()) }

    val totalCount = remember { ComponentLibraryRegistry.getAllComponents().size }
    val results = remember(filter) { ComponentLibraryRegistry.advancedSearch(filter) }
    val familyCounts = remember(
        filter.query,
        filter.selectedCategories,
        filter.supportLevels,
        filter.switchableOnly,
        filter.pinCountFilter
    ) {
        ComponentLibraryRegistry.familyCounts(filter)
    }
    val categoryCounts = remember(
        filter.query,
        filter.selectedFamily,
        filter.supportLevels,
        filter.switchableOnly,
        filter.pinCountFilter
    ) {
        ComponentLibraryRegistry.categoryCounts(filter)
    }
    val allMatchingCount = remember(categoryCounts) { categoryCounts.values.sum() }
    val useGroupedSections = filter.query.isBlank() &&
        (filter.sortMode == ComponentSortMode.RELEVANCE || filter.sortMode == ComponentSortMode.CATEGORY)
    val groupedResults = remember(results, useGroupedSections) {
        if (!useGroupedSections) emptyMap()
        else {
            val map = linkedMapOf<ComponentFamily, MutableList<ComponentSpec>>()
            ComponentFamily.entries.forEach { map[it] = mutableListOf() }
            results.forEach { spec ->
                map[ComponentLibraryRegistry.familyOf(spec)]?.add(spec)
            }
            map.filterValues { it.isNotEmpty() }
        }
    }
    val filteredPresets = remember(customPresets, filter) {
        if (filter.switchableOnly || filter.pinCountFilter != PinCountFilter.ALL || filter.supportLevels.isNotEmpty() || filter.selectedFamily != null) {
            emptyList()
        } else {
            val q = filter.query.trim().lowercase()
            customPresets.filter { preset ->
                (filter.selectedCategories.isEmpty() || preset.category in filter.selectedCategories) &&
                    (q.isEmpty() || preset.name.lowercase().contains(q) || preset.baseTypeId.lowercase().contains(q))
            }
        }
    }

    Column(
        modifier = modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Header with result counter & sort control
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = "Component Palette",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${results.size} of $totalCount parts",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.voltagePositive,
                    maxLines = 1,
                    modifier = Modifier.testTag("palette_result_count_text")
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (filter.hasAnyFilter) {
                    IconButton(
                        onClick = { filter = ComponentSearchFilter(sortMode = filter.sortMode) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_header_reset_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterAltOff,
                            contentDescription = "Clear all filters",
                            tint = labColors.warningColor
                        )
                    }
                }
                Box {
                    TextButton(
                        onClick = { showSortMenu = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_sort_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort components",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = filter.sortMode.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        ComponentSortMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(mode.label) },
                                trailingIcon = {
                                    if (filter.sortMode == mode) {
                                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    }
                                },
                                onClick = {
                                    filter = filter.copy(sortMode = mode)
                                    showSortMenu = false
                                },
                                modifier = Modifier.testTag("palette_sort_option_${mode.name}")
                            )
                        }
                    }
                }
                if (onClose != null) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close component library"
                        )
                    }
                }
            }
        }

        // Advanced Multi-Keyword Search Bar with Clear & Filter Drawer Toggle
        OutlinedTextField(
            value = filter.query,
            onValueChange = { filter = filter.copy(query = it) },
            placeholder = {
                Text(
                    text = "Search name, ref (CB, R), spec...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(Icons.Default.Search, contentDescription = null)
            },
            trailingIcon = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(end = 2.dp)
                ) {
                    if (filter.query.isNotEmpty()) {
                        IconButton(
                            onClick = { filter = filter.copy(query = "") },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("palette_clear_search_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                    IconButton(
                        onClick = { filtersExpanded = !filtersExpanded },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_filter_toggle_btn")
                    ) {
                        BadgedBox(
                            badge = {
                                if (filter.activeFacetCount > 0) {
                                    Badge { Text(filter.activeFacetCount.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = if (filtersExpanded) "Hide advanced filters" else "Show advanced filters",
                                tint = if (filtersExpanded || filter.activeFacetCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("palette_search_input")
        )

        // Core Electronics Family Strip: Resistors, Capacitors, Inductors, Transistors, Op-Amps
        if (!filtersExpanded) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .testTag("palette_family_bar"),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = filter.selectedFamily == null,
                    onClick = { filter = filter.copy(selectedFamily = null) },
                    label = {
                        Text(
                            text = "All Parts",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("palette_family_all")
                )
                CoreFamilies.forEach { family ->
                    val count = familyCounts[family] ?: 0
                    val isSelected = filter.selectedFamily == family
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            filter = filter.copy(selectedFamily = if (isSelected) null else family)
                        },
                        label = {
                            Text(
                                text = "${family.shortCode} · ${family.label} ($count)",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("palette_family_${family.name.lowercase()}")
                    )
                }
            }
        }

        // Primary Category Filter Strip with Live Match Counts (Multi-Select)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .testTag("palette_category_bar"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = filter.selectedCategories.isEmpty(),
                onClick = { filter = filter.copy(selectedCategories = emptySet()) },
                label = {
                    Text(
                        text = "All ($allMatchingCount)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier.testTag("palette_cat_all")
            )
            ComponentCategory.entries.forEach { cat ->
                val count = categoryCounts[cat] ?: 0
                val isSelected = cat in filter.selectedCategories
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        val updated = if (isSelected) {
                            filter.selectedCategories - cat
                        } else {
                            filter.selectedCategories + cat
                        }
                        filter = filter.copy(selectedCategories = updated)
                    },
                    label = {
                        Text(
                            text = "${cat.code}. ${cat.displayName} ($count)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.testTag("palette_cat_${cat.code}")
                )
            }
        }

        // Expandable Advanced Filter Drawer (Categories Grid, Simulation Model, Switchable, Pin Count)
        AnimatedVisibility(
            visible = filtersExpanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Surface(
                tonalElevation = 3.dp,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("palette_advanced_filters_panel")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 170.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Categories (multi-select)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (filter.selectedCategories.isNotEmpty()) {
                            TextButton(
                                onClick = { filter = filter.copy(selectedCategories = emptySet()) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("All", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ComponentCategory.entries.forEach { cat ->
                            val count = categoryCounts[cat] ?: 0
                            val selected = cat in filter.selectedCategories
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        filter.selectedCategories - cat
                                    } else {
                                        filter.selectedCategories + cat
                                    }
                                    filter = filter.copy(selectedCategories = next)
                                },
                                label = {
                                    Text(
                                        text = "${cat.code} · ${cat.displayName} ($count)",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("palette_grid_cat_${cat.code}")
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Simulation Engine",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SimulationSupportLevel.entries.forEach { lvl ->
                            val selected = lvl in filter.supportLevels
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val next = if (selected) {
                                        filter.supportLevels - lvl
                                    } else {
                                        filter.supportLevels + lvl
                                    }
                                    filter = filter.copy(supportLevels = next)
                                },
                                label = {
                                    Text(
                                        text = lvl.badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("palette_sim_${lvl.name}")
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        text = "Capabilities & Terminals",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = filter.switchableOnly,
                            onClick = { filter = filter.copy(switchableOnly = !filter.switchableOnly) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.PowerSettingsNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "ON/OFF Switchable",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("palette_filter_switchable")
                        )
                        PinCountFilter.entries.forEach { pinFilter ->
                            FilterChip(
                                selected = filter.pinCountFilter == pinFilter,
                                onClick = { filter = filter.copy(pinCountFilter = pinFilter) },
                                label = {
                                    Text(
                                        text = pinFilter.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("palette_pins_${pinFilter.name}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (filter.hasAnyFilter) {
                            OutlinedButton(
                                onClick = { filter = ComponentSearchFilter(sortMode = filter.sortMode) },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("palette_reset_filters_btn")
                            ) {
                                Text("Reset Filters", style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        TextButton(
                            onClick = { filtersExpanded = false },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text("Done")
                        }
                    }
                }
            }
        }

        // Component Results List or Helpful Empty State
        if (results.isEmpty() && filteredPresets.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("palette_empty_state"),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = "No matching components",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (filter.query.isNotBlank()) {
                            "No parts match \"${filter.query}\" with the active filters."
                        } else {
                            "No parts match the selected category and spec filters."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    FilledTonalButton(
                        onClick = { filter = ComponentSearchFilter(sortMode = filter.sortMode) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("palette_empty_reset_btn")
                    ) {
                        Text("Clear Search & Filters")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("palette_component_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                if (filteredPresets.isNotEmpty() && onPlacePreset != null) {
                    item(key = "presets_header") {
                        Text(
                            text = "Saved Presets",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = labColors.currentFlow
                        )
                    }
                    items(filteredPresets, key = { "preset_${it.id}" }) { preset ->
                        Card(
                            onClick = { onPlacePreset(preset) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("palette_preset_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = preset.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Preset • ${preset.baseTypeId}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.AddCircleOutline,
                                    contentDescription = "Place ${preset.name}",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                if (useGroupedSections && groupedResults.isNotEmpty()) {
                    groupedResults.forEach { (family, specs) ->
                        val isCollapsed = family in collapsedFamilies
                        item(key = "header_${family.name}") {
                            PaletteFamilySectionHeader(
                                family = family,
                                count = specs.size,
                                collapsed = isCollapsed,
                                onToggle = {
                                    collapsedFamilies = if (isCollapsed) {
                                        collapsedFamilies - family
                                    } else {
                                        collapsedFamilies + family
                                    }
                                }
                            )
                        }
                        if (!isCollapsed) {
                            items(specs, key = { it.typeId }) { spec ->
                                PaletteComponentCard(
                                    spec = spec,
                                    onClick = { onPlaceComponent(spec.typeId) }
                                )
                            }
                        }
                    }
                } else {
                    items(results, key = { it.typeId }) { spec ->
                        PaletteComponentCard(
                            spec = spec,
                            onClick = { onPlaceComponent(spec.typeId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaletteFamilySectionHeader(
    family: ComponentFamily,
    count: Int,
    collapsed: Boolean,
    onToggle: () -> Unit
) {
    val labColors = LocalLabColors.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .testTag("palette_section_header_${family.name}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = family.shortCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = family.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "($count)",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = labColors.voltagePositive
                )
            }
            Icon(
                imageVector = if (collapsed) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                contentDescription = if (collapsed) "Expand ${family.label}" else "Collapse ${family.label}",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PaletteComponentCard(
    spec: ComponentSpec,
    onClick: () -> Unit
) {
    val labColors = LocalLabColors.current
    val switchable = remember(spec.typeId) { ComponentLibraryRegistry.isSwitchable(spec) }
    val previewSummary = spec.datasheetSummary.ifBlank { spec.description }

    Card(
        onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("palette_place_${spec.typeId}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = spec.category.code,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                        color = labColors.voltagePositive
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = spec.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${spec.refPrefix} • ${spec.pins.size}p • ${spec.supportLevel.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = labColors.currentFlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (switchable) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = labColors.logicHigh.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "ON/OFF",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = labColors.logicHigh,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                if (previewSummary.isNotBlank()) {
                    Text(
                        text = previewSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Icon(
                imageVector = Icons.Default.AddCircleOutline,
                contentDescription = "Place ${spec.name}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}
