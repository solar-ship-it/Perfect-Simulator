package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.db.SimHistoryEntity
import com.example.data.settings.UserSettings
import com.example.domain.model.CircuitProject
import com.example.domain.model.SymbolStandard
import com.example.domain.registry.CircuitTemplates
import com.example.simulation.SimulationConfig
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import com.example.data.storage.SingleLineDiagramPdfExporter
import com.example.data.storage.SldProjectMeta
import com.example.ui.viewmodel.ExportFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsScreen(
    activeProject: CircuitProject,
    projects: List<CircuitProject>,
    history: List<SimHistoryEntity>,
    initialTab: Int = 0,
    cloudProjectIds: Set<String> = emptySet(),
    isCloudSyncing: Boolean = false,
    onSyncActiveToCloud: () -> Unit = {},
    onOpenProject: (CircuitProject) -> Unit,
    onLoadTemplate: (CircuitProject) -> Unit,
    onCreateNew: (String, String) -> Unit,
    onDuplicate: (CircuitProject) -> Unit,
    onDelete: (String) -> Unit,
    onExportProject: (ExportFormat) -> Unit,
    onSaveProjectExport: (ExportFormat) -> Unit = {},
    onImportJson: (String) -> Unit,
    onRenameActive: (String, String) -> Unit,
    onMoveProjectToFolder: (CircuitProject, String) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var tabIndex by remember(initialTab) { mutableIntStateOf(initialTab) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var folderTargetProject by remember { mutableStateOf<CircuitProject?>(null) }
    var showQuickExportMenu by remember { mutableStateOf(false) }
    val presetFolders = remember(projects) {
        (listOf("General", "Analog", "Power Lab", "Digital", "RF", "Filters") + projects.map { it.folder }).distinct()
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val maxBytes = 2 * 1024 * 1024
                    val buffer = ByteArray(8192)
                    val out = java.io.ByteArrayOutputStream()
                    var total = 0
                    while (true) {
                        val read = stream.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) throw IllegalArgumentException("File exceeds 2 MB limit")
                        out.write(buffer, 0, read)
                    }
                    out.toString(Charsets.UTF_8.name())
                }
            }.getOrNull()?.let { json -> onImportJson(json) }
        }
    }

    val folders = remember(projects) { listOf("All") + projects.map { it.folder }.distinct() }
    val filteredProjects = remember(projects, selectedFolder, searchQuery) {
        projects.filter { p ->
            (selectedFolder == "All" || p.folder == selectedFolder) &&
                (searchQuery.isBlank() || p.name.contains(searchQuery, ignoreCase = true) || p.folder.contains(searchQuery, ignoreCase = true))
        }
    }
    var selectedTemplateFolder by remember { mutableStateOf("All") }
    val allTemplates = remember { CircuitTemplates.getAllTemplates() }
    val templateFolders = remember(allTemplates) { listOf("All") + allTemplates.map { it.folder }.distinct() }
    val filteredTemplates = remember(allTemplates, selectedTemplateFolder, searchQuery) {
        allTemplates.filter { tpl ->
            (selectedTemplateFolder == "All" || tpl.folder == selectedTemplateFolder) &&
                (searchQuery.isBlank() ||
                    tpl.name.contains(searchQuery, ignoreCase = true) ||
                    tpl.folder.contains(searchQuery, ignoreCase = true) ||
                    tpl.description.contains(searchQuery, ignoreCase = true))
        }
    }

    Column(
        modifier = modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Clean Two-Row Header (prevents title crushing on narrow phones)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        "Files & Templates",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Active: ${activeProject.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.testTag("projects_settings_btn")) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                    }
                    FilledTonalButton(
                        onClick = { showCreateDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("projects_new_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    TextButton(
                        onClick = { showQuickExportMenu = true },
                        modifier = Modifier.testTag("projects_export_menu_btn")
                    ) {
                        Icon(Icons.Default.IosShare, contentDescription = "Export Active Diagram", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    DropdownMenu(expanded = showQuickExportMenu, onDismissRequest = { showQuickExportMenu = false }) {
                        DropdownMenuItem(text = { Text("Save PNG Diagram") }, onClick = { showQuickExportMenu = false; onSaveProjectExport(ExportFormat.PNG) })
                        DropdownMenuItem(text = { Text("Share PNG Diagram") }, onClick = { showQuickExportMenu = false; onExportProject(ExportFormat.PNG) })
                        DropdownMenuItem(text = { Text("Save PDF Report") }, onClick = { showQuickExportMenu = false; onSaveProjectExport(ExportFormat.PDF) })
                        DropdownMenuItem(text = { Text("Share PDF Report") }, onClick = { showQuickExportMenu = false; onExportProject(ExportFormat.PDF) })
                        DropdownMenuItem(text = { Text("Share CAD Substation SLD (PDF)") }, onClick = { showQuickExportMenu = false; SingleLineDiagramPdfExporter.shareSldPdf(context, SldProjectMeta(projectName = activeProject.name)) })
                    }
                }
                TextButton(
                    onClick = onSyncActiveToCloud,
                    enabled = !isCloudSyncing,
                    modifier = Modifier.testTag("projects_cloud_sync_btn")
                ) {
                    if (isCloudSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.CloudUpload, contentDescription = "Sync active project to cloud", modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Sync", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { showRenameDialog = true }) {
                    Icon(Icons.Default.Edit, contentDescription = "Rename Active", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Rename", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain")) },
                    modifier = Modifier.testTag("import_project_btn")
                ) {
                    Icon(Icons.Default.FileOpen, contentDescription = "Import JSON", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (tabIndex < 2) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(if (tabIndex == 0) "Search saved circuits..." else "Search ${allTemplates.size} templates (HT/LT/PFI panels, battery, house wiring, timers)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
            )
        }

        TabRow(selectedTabIndex = tabIndex) {
            Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Saved (${projects.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Templates (${allTemplates.size})", maxLines = 1, overflow = TextOverflow.Ellipsis) })
            Tab(selected = tabIndex == 2, onClick = { tabIndex = 2 }, text = { Text("History", maxLines = 1, overflow = TextOverflow.Ellipsis) })
        }

        when (tabIndex) {
            0 -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    folders.forEach { f ->
                        FilterChip(selected = selectedFolder == f, onClick = { selectedFolder = f }, label = { Text(f) })
                    }
                }
                if (filteredProjects.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .testTag("projects_empty_state"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FolderOpen,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = if (searchQuery.isNotBlank() || selectedFolder != "All") {
                                    "No matching circuits in this folder"
                                } else {
                                    "No saved circuits yet"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (searchQuery.isNotBlank() || selectedFolder != "All") {
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedFolder = "All"
                                    },
                                    modifier = Modifier.testTag("projects_clear_filter_btn")
                                ) {
                                    Text("Clear Filter")
                                }
                            } else {
                                FilledTonalButton(onClick = { showCreateDialog = true }) {
                                    Text("Create New Project")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filteredProjects, key = { it.id }) { proj ->
                            Surface(
                                onClick = { onOpenProject(proj) },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("project_card_${proj.id}")
                            ) {
                                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                proj.name,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            if (proj.id in cloudProjectIds) {
                                                Icon(
                                                    imageVector = Icons.Default.CloudDone,
                                                    contentDescription = "Synced to cloud",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            "${proj.folder} • ${proj.components.size} parts • ${proj.wires.size} wires",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { folderTargetProject = proj },
                                        modifier = Modifier.testTag("project_folder_btn_${proj.id}")
                                    ) {
                                        Icon(Icons.Default.FolderOpen, contentDescription = "Move to Folder")
                                    }
                                    IconButton(
                                        onClick = { onDuplicate(proj) },
                                        modifier = Modifier.testTag("project_duplicate_btn_${proj.id}")
                                    ) {
                                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate Project")
                                    }
                                    var showCardExport by remember(proj.id) { mutableStateOf(false) }
                                    Box {
                                        IconButton(onClick = { showCardExport = true }) {
                                            Icon(Icons.Default.Share, contentDescription = "Export / Share Project")
                                        }
                                        DropdownMenu(expanded = showCardExport, onDismissRequest = { showCardExport = false }) {
                                            DropdownMenuItem(text = { Text("Save PNG Diagram") }, onClick = { showCardExport = false; onOpenProject(proj); onSaveProjectExport(ExportFormat.PNG) })
                                            DropdownMenuItem(text = { Text("Share PNG Diagram") }, onClick = { showCardExport = false; onOpenProject(proj); onExportProject(ExportFormat.PNG) })
                                            DropdownMenuItem(text = { Text("Save PDF Report") }, onClick = { showCardExport = false; onOpenProject(proj); onSaveProjectExport(ExportFormat.PDF) })
                                            DropdownMenuItem(text = { Text("Share PDF Report") }, onClick = { showCardExport = false; onOpenProject(proj); onExportProject(ExportFormat.PDF) })
                                            DropdownMenuItem(text = { Text("Share .psim.json") }, onClick = { showCardExport = false; onOpenProject(proj); onExportProject(ExportFormat.PROJECT_JSON) })
                                            DropdownMenuItem(text = { Text("Share CAD Substation SLD") }, onClick = { showCardExport = false; onOpenProject(proj); SingleLineDiagramPdfExporter.shareSldPdf(context, SldProjectMeta(projectName = proj.name)) })
                                        }
                                    }
                                    IconButton(
                                        onClick = { onDelete(proj.id) },
                                        modifier = Modifier.testTag("project_delete_btn_${proj.id}")
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete Project")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    templateFolders.forEach { f ->
                        FilterChip(
                            selected = selectedTemplateFolder == f,
                            onClick = { selectedTemplateFolder = f },
                            label = { Text(f) }
                        )
                    }
                }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(filteredTemplates, key = { it.id }) { tpl ->
                        Surface(
                            onClick = { onLoadTemplate(tpl) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tpl.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${tpl.folder} • ${tpl.components.size} parts",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        tpl.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Default.ChevronRight, contentDescription = "Open ${tpl.name}", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
            2 -> {
                val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.US) }
                LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(history, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(item.projectName, fontWeight = FontWeight.SemiBold)
                                    Text(fmt.format(Date(item.timestamp)), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                                }
                                Text("${item.mode} • ${item.summary} (${item.elapsedMs}ms)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var name by remember { mutableStateOf("New Engineering Project") }
        var folder by remember { mutableStateOf(if (selectedFolder != "All") selectedFolder else "Power Lab") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Circuit Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Project Name") }, singleLine = true)
                    OutlinedTextField(value = folder, onValueChange = { folder = it }, label = { Text("Folder") }, singleLine = true)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetFolders.forEach { preset ->
                            FilterChip(
                                selected = folder == preset,
                                onClick = { folder = preset },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showCreateDialog = false; onCreateNew(name, folder) }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    folderTargetProject?.let { target ->
        var folderInput by remember(target.id) { mutableStateOf(target.folder) }
        AlertDialog(
            onDismissRequest = { folderTargetProject = null },
            title = { Text("Move to Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        target.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = folderInput,
                        onValueChange = { folderInput = it },
                        label = { Text("Folder Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("move_folder_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presetFolders.forEach { preset ->
                            FilterChip(
                                selected = folderInput == preset,
                                onClick = { folderInput = preset },
                                label = { Text(preset, maxLines = 1) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onMoveProjectToFolder(target, folderInput)
                        folderTargetProject = null
                    },
                    modifier = Modifier.testTag("move_folder_confirm_btn")
                ) {
                    Text("Move")
                }
            },
            dismissButton = { TextButton(onClick = { folderTargetProject = null }) { Text("Cancel") } }
        )
    }

    if (showRenameDialog) {
        var name by remember(activeProject.id) { mutableStateOf(activeProject.name) }
        var folder by remember(activeProject.id) { mutableStateOf(activeProject.folder) }
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text("Edit Project Details") },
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
    userDisplayName: String? = null,
    userEmail: String? = null,
    syncedProjectsCount: Int = 0,
    onSignOut: () -> Unit = {},
    onSetTheme: (AppThemeMode) -> Unit,
    onSetStandard: (SymbolStandard) -> Unit,
    onSetCurrency: (com.example.domain.model.AppCurrency) -> Unit = {},
    onSetElectronFlow: (Boolean) -> Unit,
    onSetShowGrid: (Boolean) -> Unit,
    onSetSnapGrid: (Boolean) -> Unit,
    onSetAutosave: (Boolean) -> Unit,
    onUpdateSimConfig: (SimulationConfig) -> Unit,
    onRenameLabPreset: (id: String, newLabel: String) -> Unit = { _, _ -> },
    onDeleteLabPreset: (String) -> Unit = {},
    onClearLabPresets: (labKey: String?) -> Unit = {},
    onImportLabPresets: (List<com.example.data.settings.SavedLabPreset>) -> Int = { 0 },
    onOpenLabPreset: (labKey: String) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var durationMs by remember(simConfig.durationSec) { mutableStateOf((simConfig.durationSec * 1000.0).toString()) }
    var timeStepUs by remember(simConfig.timeStepSec) { mutableStateOf((simConfig.timeStepSec * 1e6).toString()) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("settings_list"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_btn")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }

        if (userEmail != null || userDisplayName != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("settings_account_card")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CloudDone, contentDescription = "Cloud account", tint = MaterialTheme.colorScheme.primary)
                            Text("Account & Cloud Sync", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (!userEmail.isNullOrBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = "Firebase Firestore active • $syncedProjectsCount cloud project(s) synced",
                            style = MaterialTheme.typography.labelMedium,
                            color = labColors.groundColor
                        )
                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("sign_out_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Theme & Symbol Standard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SymbolStandard.entries.forEach { std ->
                            FilterChip(
                                selected = settings.symbolStandard == std,
                                onClick = { onSetStandard(std) },
                                label = { Text(std.label) }
                            )
                        }
                    }
                    Text(
                        "Currency (Solar ROI & Cost Calculators)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        com.example.domain.model.AppCurrency.entries.forEach { cur ->
                            FilterChip(
                                selected = settings.currency == cur,
                                onClick = { onSetCurrency(cur) },
                                label = { Text(cur.shortLabel, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag("currency_chip_${cur.code.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Editor & Animation", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SettingsToggleRow("Show Canvas Grid", settings.showGrid, onSetShowGrid)
                    SettingsToggleRow("Snap Components to Grid", settings.snapToGrid, onSetSnapGrid)
                    SettingsToggleRow("Electron Flow Mode (- → +)", settings.electronFlowMode, onSetElectronFlow)
                    SettingsToggleRow("Autosave & Recovery", settings.autosaveEnabled, onSetAutosave)
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Solver Parameters", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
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
                    FilledTonalButton(onClick = {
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

        item {
            PresetManagerSection(
                presets = settings.savedLabPresets,
                onRenamePreset = onRenameLabPreset,
                onDeletePreset = onDeleteLabPreset,
                onClearPresets = onClearLabPresets,
                onImportPresets = onImportLabPresets,
                onOpenLab = onOpenLabPreset
            )
        }

        item {
            CompanyBrandingCard()
        }

        item {
            val uriHandler = LocalUriHandler.current
            val linkedInUrl = stringResource(R.string.about_linkedin_url)
            val gitHubUrl = stringResource(R.string.about_github_url)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("settings_about_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = "About", tint = MaterialTheme.colorScheme.primary)
                        Text("About", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Perfect Simulator — Electrical & Electronics Engineering Workbench",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.profile_atikul),
                            contentDescription = stringResource(R.string.about_profile_photo_desc),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                .testTag("about_profile_image")
                        )
                        Column(
                            modifier = Modifier.weight(1f).testTag("about_developer_text"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "MD Atikul Islam",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Software Developer • M.Sc. in EEE",
                                style = MaterialTheme.typography.bodySmall,
                                color = labColors.voltagePositive
                            )
                            Text(
                                text = "atikuldesk@gmail.com",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { runCatching { uriHandler.openUri(linkedInUrl) } },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("about_linkedin_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.about_linkedin),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { runCatching { uriHandler.openUri(gitHubUrl) } },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("about_github_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Code,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.about_github),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("settings_version_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.settings_version_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        color = labColors.voltagePositive,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("settings_version_text")
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(end = 12.dp)
        )
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}
