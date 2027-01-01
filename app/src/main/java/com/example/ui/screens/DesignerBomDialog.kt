package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.storage.BomExporter
import com.example.data.storage.BomItem
import com.example.domain.model.AppCurrency
import com.example.domain.model.CircuitProject
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun DesignerBomDialog(
    project: CircuitProject,
    currency: AppCurrency,
    onDismiss: () -> Unit,
    onSelectComponent: (String) -> Unit,
    onShareCsv: () -> Unit,
    onSharePdf: () -> Unit,
    onCopiedToast: (String) -> Unit
) {
    val labColors = LocalLabColors.current
    val clipboard = LocalClipboardManager.current
    val bomItems = remember(project) { BomExporter.generateBom(project) }
    val rate = remember(currency) { BomExporter.currencyFromUsdRate(currency) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val unitCostOverrides = remember { mutableStateMapOf<String, Double>() }
    var editingItem by remember { mutableStateOf<BomItem?>(null) }
    var editCostDraft by remember { mutableStateOf("") }

    val categories = remember(bomItems) {
        listOf("All") + bomItems.map { it.categoryName }.distinct().sorted()
    }
    if (selectedCategory !in categories) selectedCategory = "All"

    val filteredItems = remember(bomItems, searchQuery, selectedCategory) {
        val q = searchQuery.trim()
        bomItems.filter { item ->
            val catOk = selectedCategory == "All" || item.categoryName == selectedCategory
            val qOk = q.isEmpty() ||
                item.name.contains(q, ignoreCase = true) ||
                item.refDesList.contains(q, ignoreCase = true) ||
                item.valueLabel.contains(q, ignoreCase = true) ||
                item.categoryName.contains(q, ignoreCase = true)
            catOk && qOk
        }
    }

    val totalParts = remember(bomItems) { bomItems.sumOf { it.quantity } }
    val totalEstimatedCost = bomItems.sumOf { item ->
        val key = "${item.typeId}_${item.valueLabel}"
        val unit = unitCostOverrides[key] ?: (item.unitCostUsd * rate)
        unit * item.quantity
    }
    val costDecimals = if (currency == AppCurrency.USD || currency == AppCurrency.EUR) 2 else 0

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 520.dp)
                .padding(16.dp)
                .testTag("bom_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Bill of Materials & Cost",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            project.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close BOM dialog")
                    }
                }

                // KPI Summary Banner
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BomKpiBox(
                        label = "Total Parts",
                        value = "$totalParts",
                        modifier = Modifier.weight(0.8f)
                    )
                    BomKpiBox(
                        label = "Unique Items",
                        value = "${bomItems.size}",
                        modifier = Modifier.weight(0.8f)
                    )
                    BomKpiBox(
                        label = "Est. Cost (${currency.code})",
                        value = currency.formatAmount(totalEstimatedCost, costDecimals),
                        highlight = labColors.voltagePositive,
                        modifier = Modifier.weight(1.4f).testTag("bom_total_cost_text")
                    )
                }

                if (bomItems.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "No components on this project yet. Add components in the Designer to generate a grouped BOM and cost summary.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search RefDes, part name, or value...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bom_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(
                            items = filteredItems,
                            key = { _, item -> "${item.typeId}_${item.valueLabel}_${item.refDesList}" }
                        ) { idx, item ->
                            val key = "${item.typeId}_${item.valueLabel}"
                            val unitCost = unitCostOverrides[key] ?: (item.unitCostUsd * rate)
                            val lineTotal = unitCost * item.quantity

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth().testTag("bom_row_$idx")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    "${item.quantity}×",
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                            Column {
                                                Text(
                                                    item.name,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    "${item.valueLabel} • ${item.categoryName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                currency.formatAmount(lineTotal, costDecimals),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = labColors.voltagePositive
                                            )
                                            TextButton(
                                                onClick = {
                                                    editingItem = item
                                                    editCostDraft = String.format(java.util.Locale.US, "%.2f", unitCost)
                                                },
                                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("bom_cost_edit_$idx")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = "Edit unit cost", modifier = Modifier.size(12.dp))
                                                Spacer(Modifier.width(3.dp))
                                                Text("${currency.formatCompact(unitCost)}/ea", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        val refs = item.refDesList.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                        refs.forEachIndexed { rIdx, ref ->
                                            val compId = item.componentIds.getOrNull(rIdx)
                                            AssistChip(
                                                onClick = {
                                                    if (compId != null) {
                                                        onSelectComponent(compId)
                                                        onDismiss()
                                                    }
                                                },
                                                label = { Text(ref, fontFamily = JetBrainsMonoFontFamily, maxLines = 1) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                editingItem?.let { item ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                "Edit Unit Cost (${currency.code}) • ${item.name} (${item.valueLabel})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = editCostDraft,
                                    onValueChange = { next ->
                                        if (next.length <= 12 && next.all { it.isDigit() || it == '.' }) {
                                            editCostDraft = next
                                        }
                                    },
                                    label = { Text("Unit (${currency.prefixSymbol})") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("bom_unit_cost_input")
                                )
                                TextButton(onClick = { editingItem = null }) {
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = {
                                        val parsed = editCostDraft.toDoubleOrNull()
                                        if (parsed != null && parsed >= 0.0) {
                                            unitCostOverrides["${item.typeId}_${item.valueLabel}"] = parsed
                                        }
                                        editingItem = null
                                    },
                                    modifier = Modifier.testTag("bom_cost_confirm_btn")
                                ) {
                                    Text("Update")
                                }
                            }
                        }
                    }
                }

                // Export / Copy Actions
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(BomExporter.formatCsvWithCost(bomItems, unitCostOverrides, currency)))
                            onCopiedToast("Copied BOM CSV with cost summary")
                        },
                        enabled = bomItems.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("bom_copy_btn")
                    ) {
                        Text("Copy CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(BomExporter.formatMarkdownBom(project.name, bomItems, unitCostOverrides, currency)))
                            onCopiedToast("Copied Markdown BOM table")
                        },
                        enabled = bomItems.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(0.95f).testTag("bom_copy_md_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Table", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = onShareCsv,
                        enabled = bomItems.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f).testTag("bom_export_csv_btn")
                    ) {
                        Text("Share CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = onSharePdf,
                        enabled = bomItems.isNotEmpty(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.weight(0.8f).testTag("bom_export_pdf_btn")
                    ) {
                        Text("PDF", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun BomKpiBox(
    label: String,
    value: String,
    highlight: androidx.compose.ui.graphics.Color? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = highlight ?: MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
