package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.SimHistoryEntity
import com.example.data.settings.UserSettings
import com.example.domain.model.CircuitProject
import com.example.domain.model.SymbolStandard
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.SimulationConfig
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import com.example.ui.viewmodel.ExportFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    activeProject: CircuitProject,
    projects: List<CircuitProject>,
    history: List<SimHistoryEntity>,
    onOpenProject: (CircuitProject) -> Unit,
    onLoadTemplate: (CircuitProject) -> Unit,
    onCreateNew: (String, String) -> Unit,
    onDuplicate: (CircuitProject) -> Unit,
    onDelete: (String) -> Unit,
    onExportProject: (ExportFormat) -> Unit,
    onImportJson: (String) -> Unit,
    onRenameActive: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) }
    var selectedFolder by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { json -> onImportJson(json) }
        }
    }

    val folders = remember(projects) { listOf("All") + projects.map { it.folder }.distinct() }
    val filteredProjects = remember(projects, selectedFolder) {
        if (selectedFolder == "All") projects else projects.filter { it.folder == selectedFolder }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("Project Manager", style = MaterialTheme.typography.titleLarge)
                Text("Active: ${activeProject.name} (${activeProject.folder})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = { showRenameDialog = true }) { Icon(Icons.Default.Edit, contentDescription = "Rename Active Project") }
                IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) }, modifier = Modifier.testTag("import_project_btn")) {
                    Icon(Icons.Default.FileOpen, contentDescription = "Import Project JSON")
                }
                FilledTonalButton(onClick = { showCreateDialog = true }, modifier = Modifier.testTag("projects_new_btn")) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }
        }

        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Saved (${projects.size})") })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Templates") })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("History (${history.size})") })
        }

        when (tabIndex) {
            0 -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { f ->
                        FilterChip(selected = selectedFolder == f, onClick = { selectedFolder = f }, label = { Text(f) })
                    }
                }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredProjects, key = { it.id }) { proj ->
                        Card(onClick = { onOpenProject(proj) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(proj.name, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${proj.folder} • ${proj.components.size} parts • ${proj.wires.size} wires",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDuplicate(proj) }) { Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate") }
                                IconButton(onClick = { onOpenProject(proj); onExportProject(ExportFormat.PROJECT_JSON) }) {
                                    Icon(Icons.Default.Share, contentDescription = "Export Project File")
                                }
                                IconButton(onClick = { onDelete(proj.id) }) { Icon(Icons.Default.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            }
            1 -> {
                val templates = remember { CircuitTemplates.getAllTemplates() }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(templates, key = { it.id }) { tpl ->
                        Card(onClick = { onLoadTemplate(tpl) }, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tpl.name, fontWeight = FontWeight.Bold)
                                    Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FilledTonalButton(onClick = { onLoadTemplate(tpl) }) { Text("Open") }
                            }
                        }
                    }
                }
            }
            2 -> {
                val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(history, key = { it.id }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.projectName, fontWeight = FontWeight.SemiBold)
                                    Text(fmt.format(Date(item.timestamp)), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                                }
                                Text("${item.mode} • ${item.summary} (${item.elapsedMs}ms)", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("New Engineering Project") }
        var folder by remember { mutableStateOf("Power Lab") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Circuit Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project Name") }, singleLine = true)
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { showCreateDialog = false; onCreateNew(name, folder) }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRenameDialog) {
        var name by remember(activeProject.id) { mutableStateOf(activeProject.name) }
        var folder by remember(activeProject.id) { mutableStateOf(activeProject.folder) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Active Project Details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = { showRenameDialog = false; onRenameActive(name, folder) }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun SettingsScreen(
    settings: UserSettings,
    simConfig: SimulationConfig,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetStandard: (SymbolStandard) -> Unit,
    onSetElectronFlow: (Boolean) -> Unit,
    onSetShowGrid: (Boolean) -> Unit,
    onSetSnapGrid: (Boolean) -> Unit,
    onSetAutosave: (Boolean) -> Unit,
    onUpdateSimConfig: (SimulationConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var durationMs by remember(simConfig.durationSec) { mutableStateOf((simConfig.durationSec * 1000.0).toString()) }
    var timeStepUs by remember(simConfig.timeStepSec) { mutableStateOf((simConfig.timeStepSec * 1e6).toString()) }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Workbench Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Interface Theme", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            AppThemeMode.DARK_LAB to "Dark Lab",
                            AppThemeMode.LIGHT_BLUEPRINT to "Light Blueprint",
                            AppThemeMode.HIGH_CONTRAST_SCOPE to "Scope Contrast",
                            AppThemeMode.SYSTEM to "System"
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = settings.themeMode == mode,
                                onClick = { onSetTheme(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Schematic Symbol Standard", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SymbolStandard.entries.forEach { std ->
                            FilterChip(
                                selected = settings.symbolStandard == std,
                                onClick = { onSetStandard(std) },
                                label = { Text(std.label) }
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Editor & Animation Preferences", style = MaterialTheme.typography.titleMedium)
                    SettingsToggleRow("Show Canvas Grid", settings.showGrid, onSetShowGrid)
                    SettingsToggleRow("Snap Components to Grid", settings.snapToGrid, onSetSnapGrid)
                    SettingsToggleRow("Electron Flow Mode (- → +)", settings.electronFlowMode, onSetElectronFlow)
                    SettingsToggleRow("Autosave & Recovery", settings.autosaveEnabled, onSetAutosave)
                }
            }
        }

        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Solver Parameters (MNA / Transient)", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = durationMs,
                            onValueChange = { durationMs = it },
                            label = { Text("Duration (ms)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = timeStepUs,
                            onValueChange = { timeStepUs = it },
                            label = { Text("Step Δt (µs)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(onClick = {
                        val dur = ((durationMs.toDoubleOrNull() ?: 40.0) / 1000.0).coerceIn(0.001, 5.0)
                        val dt = ((timeStepUs.toDoubleOrNull() ?: 200.0) / 1e6).coerceIn(1e-6, 0.05)
                        onUpdateSimConfig(simConfig.copy(durationSec = dur, timeStepSec = dt))
                    }) {
                        Text("Apply Solver Settings")
                    }
                    Text(
                        "Engine: Modified Nodal Analysis + Newton-Raphson (tol=${simConfig.convergenceTolV}V, maxIter=${simConfig.maxNrIterations})",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = labColors.voltagePositive
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
