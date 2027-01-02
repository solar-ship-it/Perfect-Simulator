package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.reference.IcCategory
import com.example.domain.reference.IcPin
import com.example.domain.reference.IcPinType
import com.example.domain.reference.IcPinoutRegistry
import com.example.domain.reference.IcSpec
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class PinFilterGroup(val label: String) {
    ALL("All Pins"),
    POWER_GND("PWR / GND"),
    ANALOG("Analog"),
    DIGITAL_CTRL("GPIO / Ctrl")
}

private fun PinFilterGroup.matches(pinType: IcPinType): Boolean = when (this) {
    PinFilterGroup.ALL -> true
    PinFilterGroup.POWER_GND -> pinType == IcPinType.POWER || pinType == IcPinType.GROUND
    PinFilterGroup.ANALOG -> pinType == IcPinType.ANALOG
    PinFilterGroup.DIGITAL_CTRL ->
        pinType == IcPinType.DIGITAL || pinType == IcPinType.CONTROL || pinType == IcPinType.OUTPUT
}

@Composable
private fun pinAccentColor(type: IcPinType): Color {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme
    return when (type) {
        IcPinType.POWER -> cs.error
        IcPinType.GROUND -> cs.onSurfaceVariant
        IcPinType.ANALOG -> labColors.warningColor
        IcPinType.DIGITAL -> cs.primary
        IcPinType.OUTPUT -> labColors.logicHigh
        IcPinType.CONTROL -> labColors.currentFlow
        IcPinType.NC -> cs.outline
    }
}

@Composable
fun IcPinoutLabPane(
    favoriteIcIds: Set<String> = emptySet(),
    onToggleFavoriteIc: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var pinnedOnly by rememberSaveable { mutableStateOf(false) }
    var selectedIcId by rememberSaveable { mutableStateOf(IcPinoutRegistry.specs.first().id) }
    var selectedPinNumber by rememberSaveable { mutableIntStateOf(1) }
    var pinFilter by rememberSaveable { mutableStateOf(PinFilterGroup.ALL) }
    var activePresetId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedCategory = remember(selectedCategoryName) {
        selectedCategoryName?.let { name -> IcCategory.entries.firstOrNull { it.name == name } }
    }

    LaunchedEffect(favoriteIcIds.size) {
        if (favoriteIcIds.isEmpty() && pinnedOnly) {
            pinnedOnly = false
        }
    }

    val matchingSpecs = remember(searchQuery, selectedCategory, pinnedOnly, favoriteIcIds) {
        val base = IcPinoutRegistry.search(searchQuery, selectedCategory)
        if (pinnedOnly) base.filter { it.id in favoriteIcIds } else base
    }

    val activeIc = remember(matchingSpecs, selectedIcId) {
        matchingSpecs.firstOrNull { it.id == selectedIcId }
            ?: matchingSpecs.firstOrNull()
    }

    val activePresets = remember(activeIc?.id) {
        activeIc?.let { IcPinoutRegistry.presetsFor(it.id) }.orEmpty()
    }
    val selectedPreset = remember(activePresets, activePresetId) {
        activePresets.firstOrNull { it.id == activePresetId }
    }

    LaunchedEffect(activeIc?.id) {
        if (activeIc != null && activeIc.allPins.none { it.number == selectedPinNumber }) {
            selectedPinNumber = activeIc.allPins.firstOrNull()?.number ?: 1
        }
    }

    val selectedPin = remember(activeIc, selectedPinNumber) {
        activeIc?.allPins?.firstOrNull { it.number == selectedPinNumber }
            ?: activeIc?.allPins?.firstOrNull()
    }

    LaunchedEffect(activeIc?.id) {
        activeIc?.let { ic ->
            val rows = buildList {
                add("Part" to ic.name)
                add("Package" to ic.packageName)
                add("Supply" to ic.supplyRange)
                add("Current Rating" to ic.maxCurrent)
                ic.allPins.sortedBy { it.number }.forEach { pin ->
                    val noteSuffix = if (pin.notes.isNotBlank()) " (${pin.notes})" else ""
                    add("Pin ${pin.number} • ${pin.name} [${pin.type.label}]" to "${pin.functions}$noteSuffix")
                }
            }
            onReportSnapshot(rows, ic.tip)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("ic_pinout_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Pinned search bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search IC, pin, I2C, PWM, 555, ESP32...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ic_search_input")
        )

        // Pinned Category filter bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedCategory == null && !pinnedOnly,
                onClick = {
                    selectedCategoryName = null
                    pinnedOnly = false
                },
                label = { Text("All (${IcPinoutRegistry.specs.size})", maxLines = 1, softWrap = false) },
                modifier = Modifier.testTag("ic_cat_all")
            )
            if (favoriteIcIds.isNotEmpty()) {
                FilterChip(
                    selected = pinnedOnly,
                    onClick = {
                        pinnedOnly = !pinnedOnly
                        if (pinnedOnly) selectedCategoryName = null
                    },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = null,
                            tint = labColors.warningColor,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Pinned (${favoriteIcIds.size})", maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("ic_cat_pinned")
                )
            }
            IcCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat && !pinnedOnly,
                    onClick = {
                        pinnedOnly = false
                        selectedCategoryName = if (selectedCategory == cat) null else cat.name
                    },
                    label = { Text(cat.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("ic_cat_${cat.name.lowercase()}")
                )
            }
        }

        if (matchingSpecs.isEmpty() || activeIc == null) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.Default.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "No ICs match \"$searchQuery\"",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    FilledTonalButton(
                        onClick = {
                            searchQuery = ""
                            selectedCategoryName = null
                        }
                    ) {
                        Text("Show All ICs")
                    }
                }
            }
        } else {
            // Pinned IC chip selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                matchingSpecs.forEach { ic ->
                    val isActive = ic.id == activeIc.id
                    val isFav = ic.id in favoriteIcIds
                    FilterChip(
                        selected = isActive,
                        onClick = {
                            selectedIcId = ic.id
                            selectedPinNumber = ic.allPins.firstOrNull()?.number ?: 1
                            pinFilter = PinFilterGroup.ALL
                            activePresetId = null
                        },
                        leadingIcon = if (isFav) {
                            {
                                Icon(
                                    Icons.Filled.Star,
                                    contentDescription = "Pinned IC",
                                    tint = labColors.warningColor,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        } else null,
                        label = {
                            Text(
                                text = ic.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        modifier = Modifier.testTag("ic_chip_${ic.id}")
                    )
                }
            }

            // Scrollable workspace
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick specs card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeIc.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${activeIc.packageName} • ${activeIc.allPins.size} pins",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val isIcFav = activeIc.id in favoriteIcIds
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onToggleFavoriteIc(activeIc.id) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("ic_fav_toggle_btn")
                                ) {
                                    Icon(
                                        imageVector = if (isIcFav) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = if (isIcFav) "Unpin IC" else "Pin favorite IC",
                                        tint = if (isIcFav) labColors.warningColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CopyIconButton(
                                    textToCopy = buildString {
                                        appendLine("${activeIc.name} (${activeIc.packageName})")
                                        appendLine("Supply: ${activeIc.supplyRange} | Current: ${activeIc.maxCurrent}")
                                        appendLine(activeIc.summary)
                                        if (activeIc.tip.isNotBlank()) append("Tip: ${activeIc.tip}")
                                    },
                                    contentDescription = "Copy IC specs",
                                    testTag = "ic_copy_specs_btn"
                                )
                            }
                        }

                        Text(
                            text = activeIc.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SpecBadge(
                                label = "SUPPLY",
                                value = activeIc.supplyRange,
                                modifier = Modifier.weight(1f)
                            )
                            SpecBadge(
                                label = "RATING",
                                value = activeIc.maxCurrent,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (activePresets.isNotEmpty()) {
                            Text(
                                text = "WORKED DESIGN PRESETS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                activePresets.forEach { preset ->
                                    FilterChip(
                                        selected = activePresetId == preset.id,
                                        onClick = {
                                            activePresetId = if (activePresetId == preset.id) null else preset.id
                                            selectedPinNumber = preset.focusPin
                                        },
                                        label = { Text(preset.label, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("ic_preset_${preset.id}")
                                    )
                                }
                            }
                            selectedPreset?.let { preset ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    modifier = Modifier.fillMaxWidth().testTag("ic_preset_detail_card")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(preset.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                            Text(
                                                preset.valuesText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        CopyIconButton(
                                            textToCopy = "${activeIc.name} — ${preset.label}: ${preset.valuesText}",
                                            contentDescription = "Copy preset values",
                                            testTag = "ic_copy_preset_btn"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Selected Pin Inspector Card
                selectedPin?.let { pin ->
                    val accent = pinAccentColor(pin.type)
                    val copyText = buildString {
                        append("${activeIc.name} • Pin ${pin.number} (${pin.name}) [${pin.type.label}]: ${pin.functions}")
                        if (pin.notes.isNotBlank()) append(" — ${pin.notes}")
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ic_selected_pin_card")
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
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = accent.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "PIN ${pin.number}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            color = accent,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(
                                        text = pin.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = pin.type.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                CopyIconButton(
                                    textToCopy = copyText,
                                    contentDescription = "Copy selected pin info",
                                    testTag = "ic_copy_pin_btn",
                                    tint = accent
                                )
                            }

                            Text(
                                text = pin.functions,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            if (pin.notes.isNotBlank()) {
                                Text(
                                    text = pin.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Pin highlight filter chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PinFilterGroup.entries.forEach { group ->
                        FilterChip(
                            selected = pinFilter == group,
                            onClick = { pinFilter = group },
                            label = { Text(group.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("ic_pin_filter_${group.name.lowercase()}")
                        )
                    }
                }

                // Interactive Package Pinout Diagram
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ic_pinout_diagram")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Tap any pin to inspect functions & copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (activeIc.rightPins.isEmpty()) {
                            To220PackageDiagram(
                                ic = activeIc,
                                selectedPinNumber = selectedPin?.number ?: 1,
                                pinFilter = pinFilter,
                                onSelectPin = { selectedPinNumber = it }
                            )
                        } else {
                            DualInlinePackageDiagram(
                                ic = activeIc,
                                selectedPinNumber = selectedPin?.number ?: 1,
                                pinFilter = pinFilter,
                                onSelectPin = { selectedPinNumber = it }
                            )
                        }

                        // Compact pin type legend
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                IcPinType.POWER,
                                IcPinType.GROUND,
                                IcPinType.ANALOG,
                                IcPinType.DIGITAL,
                                IcPinType.OUTPUT,
                                IcPinType.CONTROL
                            ).forEach { type ->
                                val c = pinAccentColor(type)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                    Text(
                                        text = type.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Engineering Tip Banner
                if (activeIc.tip.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = labColors.warningColor,
                                modifier = Modifier.size(18.dp).padding(top = 1.dp)
                            )
                            Text(
                                text = activeIc.tip,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpecBadge(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DualInlinePackageDiagram(
    ic: IcSpec,
    selectedPinNumber: Int,
    pinFilter: PinFilterGroup,
    onSelectPin: (Int) -> Unit
) {
    val rowCount = maxOf(ic.leftPins.size, ic.rightPins.size)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Left pin column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.End
        ) {
            for (i in 0 until rowCount) {
                val pin = ic.leftPins.getOrNull(i)
                if (pin != null) {
                    PinPill(
                        pin = pin,
                        isLeft = true,
                        isSelected = pin.number == selectedPinNumber,
                        isHighlighted = pinFilter.matches(pin.type),
                        onClick = { onSelectPin(pin.number) }
                    )
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
        }

        // Package center body
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .widthIn(min = 68.dp, max = 92.dp)
                .height((rowCount * 54 - 6).coerceAtLeast(120).dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Orientation notch (DIP) or USB port indicator (MCU)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (-1).dp)
                        .size(width = if (ic.category == IcCategory.MCU) 28.dp else 22.dp, height = 10.dp)
                        .clip(RoundedCornerShape(bottomStart = 10.dp, bottomEnd = 10.dp))
                        .background(MaterialTheme.colorScheme.outline)
                )

                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = ic.name.substringBefore(' '),
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                    Text(
                        text = "${ic.allPins.size}-PIN",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }

                // Pin 1 indicator dot
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 8.dp, top = 16.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }

        // Right pin column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            for (i in 0 until rowCount) {
                val pin = ic.rightPins.getOrNull(i)
                if (pin != null) {
                    PinPill(
                        pin = pin,
                        isLeft = false,
                        isSelected = pin.number == selectedPinNumber,
                        isHighlighted = pinFilter.matches(pin.type),
                        onClick = { onSelectPin(pin.number) }
                    )
                } else {
                    Spacer(Modifier.height(48.dp))
                }
            }
        }
    }
}

@Composable
private fun To220PackageDiagram(
    ic: IcSpec,
    selectedPinNumber: Int,
    pinFilter: PinFilterGroup,
    onSelectPin: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Metal heatsink tab
        Surface(
            shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .width(180.dp)
                .height(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                )
            }
        }
        // Plastic epoxy body
        Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .width(196.dp)
                .height(74.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = ic.name.substringBefore(' '),
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "TO-220 • Front View",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        // 3 inline legs
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ic.leftPins.forEach { pin ->
                val accent = pinAccentColor(pin.type)
                val isSelected = pin.number == selectedPinNumber
                val alpha = if (pinFilter.matches(pin.type) || isSelected) 1f else 0.32f
                Surface(
                    onClick = { onSelectPin(pin.number) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) accent else accent.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .alpha(alpha)
                        .testTag("ic_pin_${pin.number}")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "${pin.number}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
                        Text(
                            text = pin.name,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPill(
    pin: IcPin,
    isLeft: Boolean,
    isSelected: Boolean,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val accent = pinAccentColor(pin.type)
    val alpha = if (isHighlighted || isSelected) 1f else 0.30f

    Surface(
        shape = RoundedCornerShape(
            topStart = if (isLeft) 10.dp else 4.dp,
            bottomStart = if (isLeft) 10.dp else 4.dp,
            topEnd = if (isLeft) 4.dp else 10.dp,
            bottomEnd = if (isLeft) 4.dp else 10.dp
        ),
        color = if (isSelected) accent.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = if (isSelected) accent else accent.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .alpha(alpha)
            .clip(
                RoundedCornerShape(
                    topStart = if (isLeft) 10.dp else 4.dp,
                    bottomStart = if (isLeft) 10.dp else 4.dp,
                    topEnd = if (isLeft) 4.dp else 10.dp,
                    bottomEnd = if (isLeft) 4.dp else 10.dp
                )
            )
            .clickable(onClick = onClick)
            .testTag("ic_pin_${pin.number}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isLeft) Arrangement.SpaceBetween else Arrangement.SpaceBetween
        ) {
            if (isLeft) {
                Text(
                    text = pin.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "${pin.number}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            } else {
                Text(
                    text = "${pin.number}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = pin.name,
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
