package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.domain.reference.SredaLiveRegistrySync
import com.example.domain.reference.SredaRegistryCategory
import com.example.domain.reference.SredaRegistrySnapshot
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SredaOfficialRegistrySection(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var snapshot by remember { mutableStateOf(SredaLiveRegistrySync.loadCache(context)) }
    var isSyncing by remember { mutableStateOf(false) }
    var syncDetailBanner by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importCategory by remember { mutableStateOf(SredaRegistryCategory.MODULE) }
    var importText by remember { mutableStateOf("") }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    var activeCategoryName by rememberSaveable { mutableStateOf("ALL") }
    var query by rememberSaveable { mutableStateOf("") }

    val offlineModuleCount = SolarEquipmentCatalog.panels.size
    val offline3PhCount = remember { SolarEquipmentCatalog.inverters.count { it.phaseLabel == "3Φ" } }
    val offline1PhCount = remember { SolarEquipmentCatalog.inverters.count { it.phaseLabel == "1Φ" } }

    val syncedModules = snapshot.countFor(SredaRegistryCategory.MODULE)
    val synced3Ph = snapshot.countFor(SredaRegistryCategory.INVERTER_3PH)
    val synced1Ph = snapshot.countFor(SredaRegistryCategory.INVERTER_1PH)

    val filteredRecords = remember(snapshot.records, activeCategoryName, query) {
        val q = query.trim()
        snapshot.records.filter { rec ->
            (activeCategoryName == "ALL" || rec.category.name == activeCategoryName) &&
                (q.isEmpty() || rec.brand.contains(q, true) || rec.model.contains(q, true) ||
                    rec.capacity.contains(q, true) || rec.labReference.contains(q, true))
        }
    }

    val lastSyncedLabel = remember(snapshot.lastSyncedEpochMs) {
        if (snapshot.lastSyncedEpochMs <= 0L) "Not synced yet"
        else SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US).format(Date(snapshot.lastSyncedEpochMs))
    }

    Column(
        modifier = modifier.fillMaxWidth().testTag("sreda_official_registry_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Full Official SREDA Registry Sync",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Built-in STC datasheets cover $offlineModuleCount panels, $offline3PhCount 3Φ inverters, and $offline1PhCount 1Φ inverters offline. Sync or paste-import from sreda.gov.bd to load all 237 modules, 269 3Φ inverters, and 46 1Φ inverters.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RegistryStatChip("Modules", "$syncedModules / 237", "STC: $offlineModuleCount", Modifier.weight(1f))
                    RegistryStatChip("3Φ Inv.", "$synced3Ph / 269", "STC: $offline3PhCount", Modifier.weight(1f))
                    RegistryStatChip("1Φ Inv.", "$synced1Ph / 46", "STC: $offline1PhCount", Modifier.weight(1f))
                }

                Text(
                    "Last sync: $lastSyncedLabel · ${snapshot.statusNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (snapshot.records.isNotEmpty()) lab.logicHigh else cs.onSurfaceVariant
                )

                syncDetailBanner?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (!isSyncing) {
                                isSyncing = true
                                syncDetailBanner = "Fetching official tables from sreda.gov.bd…"
                                scope.launch {
                                    val result = SredaLiveRegistrySync.syncAllFromSreda(context, snapshot)
                                    snapshot = result.snapshot
                                    syncDetailBanner = result.perCategory.joinToString("\n") { outcome ->
                                        if (outcome.errorMessage == null) {
                                            "${outcome.category.shortLabel}: ${outcome.fetchedCount} rows synced"
                                        } else {
                                            "${outcome.category.shortLabel}: ${outcome.errorMessage}"
                                        }
                                    }
                                    isSyncing = false
                                }
                            }
                        },
                        enabled = !isSyncing,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("sreda_sync_all_btn")
                    ) {
                        if (isSyncing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = cs.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSyncing) "Syncing…" else "Sync All", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = {
                            importFeedback = null
                            showImportDialog = true
                        },
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("sreda_import_table_btn")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import CSV/HTML", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SredaRegistryCategory.entries.forEach { cat ->
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(cat.url)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).testTag("sd_open_sreda_${cat.name.lowercase()}")
                        ) {
                            Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        if (showImportDialog) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth().testTag("sreda_import_card")
            ) {
                Column(
                    Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Import SREDA Table / CSV", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Open any SREDA portal link, copy the table rows (tab-separated), CSV, or HTML <table>, select the category, and paste below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SredaRegistryCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = importCategory == cat,
                                onClick = { importCategory = cat },
                                label = { Text(cat.shortLabel, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = importText,
                        onValueChange = { importText = it },
                        placeholder = { Text("1, LONGi, LR8-66HGD-625M, 625 Wp, BDS IEC 61215, BSTI Ref# 110484") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 160.dp)
                            .testTag("sreda_import_text_input")
                    )
                    importFeedback?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                        TextButton(onClick = { showImportDialog = false }) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val (updated, count) = SredaLiveRegistrySync.mergeImportedRecords(
                                    context = context,
                                    category = importCategory,
                                    rawText = importText,
                                    existingSnapshot = snapshot
                                )
                                if (count > 0) {
                                    snapshot = updated
                                    importText = ""
                                    showImportDialog = false
                                    syncDetailBanner = "Imported $count ${importCategory.shortLabel} records offline."
                                } else {
                                    importFeedback = "No valid rows found. Include at least Brand, Model, and Capacity columns."
                                }
                            },
                            modifier = Modifier.testTag("sreda_import_confirm_btn")
                        ) {
                            Text("Import")
                        }
                    }
                }
            }
        }

        if (snapshot.records.isNotEmpty()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search synced official list (brand, model, Ref#)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("sreda_registry_search_input")
            )
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL" to "All (${snapshot.records.size})")
                    .plus(SredaRegistryCategory.entries.map { it.name to "${it.shortLabel} (${snapshot.countFor(it)})" })
                    .forEach { (key, label) ->
                        FilterChip(
                            selected = activeCategoryName == key,
                            onClick = { activeCategoryName = key },
                            label = { Text(label, maxLines = 1) },
                            modifier = Modifier.testTag("sreda_registry_filter_${key.lowercase()}")
                        )
                    }
            }

            val previewLimit = 80
            Text(
                if (filteredRecords.size > previewLimit) {
                    "Showing first $previewLimit of ${filteredRecords.size} matched official SREDA records (narrow search to filter)"
                } else {
                    "${filteredRecords.size} official SREDA records cached offline"
                },
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant
            )

            OfficialRegistryTable(
                records = filteredRecords.take(previewLimit),
                onCopy = { rec ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val summary = "${rec.brand} ${rec.model} | ${rec.capacity} | ${rec.standards} | ${rec.labReference}"
                    cm?.setPrimaryClip(ClipData.newPlainText("${rec.brand} ${rec.model}", summary))
                }
            )
        }
    }
}

@Composable
private fun RegistryStatChip(
    title: String,
    syncedText: String,
    offlineText: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1)
            Text(
                syncedText,
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                offlineText,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
