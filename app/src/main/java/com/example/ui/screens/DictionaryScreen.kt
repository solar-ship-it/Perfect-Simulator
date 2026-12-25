package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.reference.DictionaryCategory
import com.example.domain.reference.DictionaryEntry
import com.example.domain.reference.DictionaryLabLink
import com.example.domain.reference.DictionaryLabLinks
import com.example.domain.reference.ElectricalDictionary
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.launch

@Composable
fun DictionaryScreen(
    onBack: () -> Unit,
    initialQuery: String? = null,
    onInitialQueryConsumed: () -> Unit = {},
    bookmarkedIds: Set<String>? = null,
    onToggleBookmark: ((String) -> Unit)? = null,
    onOpenRelatedTool: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("dictionary_back_btn")
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Column {
                    Text(
                        "Electrical & Electronics Dictionary",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "${ElectricalDictionary.entries.size} engineering terms, symbols & formulas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        DictionaryPane(
            initialQuery = initialQuery,
            onInitialQueryConsumed = onInitialQueryConsumed,
            bookmarkedIds = bookmarkedIds,
            onToggleBookmark = onToggleBookmark,
            onOpenRelatedTool = onOpenRelatedTool,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun DictionaryPane(
    initialQuery: String? = null,
    onInitialQueryConsumed: () -> Unit = {},
    bookmarkedIds: Set<String>? = null,
    onToggleBookmark: ((String) -> Unit)? = null,
    onOpenRelatedTool: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    var searchQuery by remember { mutableStateOf("") }
    LaunchedEffect(initialQuery) {
        if (!initialQuery.isNullOrBlank()) {
            searchQuery = initialQuery
            onInitialQueryConsumed()
        }
    }
    var selectedCategory by remember { mutableStateOf<DictionaryCategory?>(null) }
    var selectedLetter by remember { mutableStateOf<Char?>(null) }
    var savedOnly by remember { mutableStateOf(false) }
    val localBookmarks = remember { mutableStateMapOf<String, Boolean>() }
    val activeBookmarks: Set<String> = bookmarkedIds ?: localBookmarks.keys
    var expandedId by remember { mutableStateOf<String?>(ElectricalDictionary.entries.firstOrNull()?.id) }

    val availableLetters = remember(selectedCategory) {
        ElectricalDictionary.availableLetters(selectedCategory)
    }

    LaunchedEffect(selectedCategory) {
        if (selectedLetter != null && selectedLetter !in availableLetters) {
            selectedLetter = null
        }
    }

    LaunchedEffect(activeBookmarks.size) {
        if (activeBookmarks.isEmpty() && savedOnly) {
            savedOnly = false
        }
    }

    val filteredEntries = remember(searchQuery, selectedCategory, selectedLetter, savedOnly, activeBookmarks) {
        val base = ElectricalDictionary.search(
            query = searchQuery,
            category = selectedCategory,
            startsWithLetter = selectedLetter
        )
        if (savedOnly) base.filter { it.id in activeBookmarks } else base
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Search box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search term, symbol (e.g. MOSFET, BESS, Ω, KCL)...") },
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
                .testTag("dictionary_search_input")
        )

        // Category Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = selectedCategory == null && !savedOnly,
                onClick = {
                    selectedCategory = null
                    savedOnly = false
                },
                label = { Text("All (${ElectricalDictionary.entries.size})") },
                modifier = Modifier.testTag("dict_cat_all")
            )
            if (activeBookmarks.isNotEmpty()) {
                FilterChip(
                    selected = savedOnly,
                    onClick = { savedOnly = !savedOnly },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Bookmark,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Saved (${activeBookmarks.size})") },
                    modifier = Modifier.testTag("dict_cat_saved")
                )
            }
            DictionaryCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategory == cat && !savedOnly,
                    onClick = {
                        savedOnly = false
                        selectedCategory = if (selectedCategory == cat) null else cat
                    },
                    label = { Text(cat.label) },
                    modifier = Modifier.testTag("dict_cat_${cat.name.lowercase()}")
                )
            }
        }

        // Compact A–Z quick-jump ribbon
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = selectedLetter == null,
                    onClick = { selectedLetter = null },
                    label = {
                        Text(
                            "A–Z",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("dict_letter_all")
                )
            }
            items(availableLetters, key = { it }) { letter ->
                FilterChip(
                    selected = selectedLetter == letter,
                    onClick = {
                        selectedLetter = if (selectedLetter == letter) null else letter
                    },
                    label = {
                        Text(
                            letter.toString(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.testTag("dict_letter_$letter")
                )
            }
        }

        // Results count row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Showing ${filteredEntries.size} of ${ElectricalDictionary.entries.size} terms",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (searchQuery.isNotEmpty() || selectedCategory != null || selectedLetter != null || savedOnly) {
                TextButton(
                    onClick = {
                        searchQuery = ""
                        selectedCategory = null
                        selectedLetter = null
                        savedOnly = false
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Reset")
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        "No matching terms found",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Try another keyword, clear letter filters, or browse all categories.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(
                        onClick = {
                            searchQuery = ""
                            selectedCategory = null
                            selectedLetter = null
                            savedOnly = false
                        }
                    ) {
                        Text("Show All Terms")
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    DictionaryEntryCard(
                        entry = entry,
                        isExpanded = expandedId == entry.id,
                        isBookmarked = entry.id in activeBookmarks,
                        onToggleExpand = {
                            expandedId = if (expandedId == entry.id) null else entry.id
                        },
                        onToggleBookmark = {
                            if (onToggleBookmark != null) {
                                onToggleBookmark(entry.id)
                            } else if (localBookmarks[entry.id] == true) {
                                localBookmarks.remove(entry.id)
                            } else {
                                localBookmarks[entry.id] = true
                            }
                        },
                        onJumpToRelated = { relatedLabel ->
                            val match = ElectricalDictionary.entries.firstOrNull {
                                it.term.equals(relatedLabel, ignoreCase = true) ||
                                    it.term.contains(relatedLabel, ignoreCase = true) ||
                                    it.symbolOrAbbr.contains(relatedLabel, ignoreCase = true)
                            }
                            if (match != null) {
                                selectedCategory = null
                                selectedLetter = null
                                savedOnly = false
                                searchQuery = ""
                                expandedId = match.id
                                val targetIdx = ElectricalDictionary.entries.indexOfFirst { it.id == match.id }
                                if (targetIdx >= 0) {
                                    scope.launch { listState.animateScrollToItem(targetIdx) }
                                }
                            } else {
                                selectedCategory = null
                                selectedLetter = null
                                savedOnly = false
                                searchQuery = relatedLabel
                            }
                        },
                        accentColor = labColors.voltagePositive,
                        formulaColor = labColors.currentFlow,
                        labLink = DictionaryLabLinks.findLabForEntry(entry),
                        onOpenRelatedTool = onOpenRelatedTool
                    )
                }
            }
        }
    }
}

@Composable
private fun DictionaryEntryCard(
    entry: DictionaryEntry,
    isExpanded: Boolean,
    isBookmarked: Boolean,
    onToggleExpand: () -> Unit,
    onToggleBookmark: () -> Unit,
    onJumpToRelated: (String) -> Unit,
    accentColor: androidx.compose.ui.graphics.Color,
    formulaColor: androidx.compose.ui.graphics.Color,
    labLink: DictionaryLabLink? = null,
    onOpenRelatedTool: ((String) -> Unit)? = null
) {
    Surface(
        onClick = onToggleExpand,
        shape = RoundedCornerShape(14.dp),
        color = if (isExpanded) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isExpanded) 1.5.dp else 1.dp,
            color = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("dict_entry_${entry.id}")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = entry.term,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = entry.symbolOrAbbr,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        if (entry.unit.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = entry.unit,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                        Text(
                            text = entry.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("dict_bookmark_${entry.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (isBookmarked) "Remove Bookmark" else "Bookmark Term",
                            tint = if (isBookmarked) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isExpanded) {
                Text(
                    text = entry.definition,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = entry.definition,
                        style = MaterialTheme.typography.bodyMedium
                    )

                    if (entry.formula.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "FORMULA / RELATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = entry.formula,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = formulaColor
                                )
                            }
                        }
                    }

                    if (labLink != null && onOpenRelatedTool != null) {
                        FilledTonalButton(
                            onClick = { onOpenRelatedTool(labLink.toolKey) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dict_open_lab_${entry.id}")
                        ) {
                            Icon(
                                imageVector = if (labLink.toolKey.startsWith("conv:")) Icons.Default.SwapHoriz else Icons.Default.Calculate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(labLink.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (entry.practicalNote.isNotBlank()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Default.Lightbulb,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp).padding(top = 2.dp)
                            )
                            Text(
                                text = entry.practicalNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (entry.relatedTerms.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "RELATED TERMS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                entry.relatedTerms.forEach { rel ->
                                    AssistChip(
                                        onClick = { onJumpToRelated(rel) },
                                        label = { Text(rel, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
