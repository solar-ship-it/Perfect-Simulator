package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.data.storage.ClientJobStore
import com.example.domain.reference.GlobalAppSearch
import com.example.domain.reference.GlobalSearchHit
import com.example.domain.reference.GlobalSearchKind
import com.example.BuildConfig
import com.example.R
import com.example.domain.calculators.ElectricalConversionCalculators
import com.example.domain.calculators.ElectricalUnitConverters
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.CircuitProject
import com.example.domain.reference.ElectricalDictionary
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.domain.registry.HouseAndBoardTemplates
import com.example.domain.registry.MotorAndSubstationTemplates
import com.example.domain.registry.PanelsAndBatteryTemplates
import com.example.simulation.SimulationMode
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private data class DomainLabModule(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val mode: SimulationMode,
    val template: CircuitProject
)

@Composable
fun HomeScreen(
    activeProject: CircuitProject,
    recentProjects: List<CircuitProject>,
    favoriteToolKeys: List<String> = emptyList(),
    recentTools: List<com.example.data.settings.RecentToolRecord> = emptyList(),
    onOpenToolKey: (String) -> Unit = {},
    onOpenSearchHit: (GlobalSearchHit) -> Unit = {},
    onClearRecentTools: () -> Unit = {},
    onNewBlankProject: (String) -> Unit,
    onOpenDesigner: () -> Unit,
    onOpenTemplate: (CircuitProject, SimulationMode) -> Unit,
    onOpenProject: (CircuitProject) -> Unit,
    onOpenTemplatesGallery: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var showNewDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("Power Lab Circuit") }
    var globalQuery by rememberSaveable { mutableStateOf("") }
    val searchHits = remember(globalQuery) {
        if (globalQuery.isBlank()) emptyList() else GlobalAppSearch.search(globalQuery, limitPerKind = 4)
    }

    val domainModules = remember {
        listOf(
            DomainLabModule("11kV Net-Meter", "Substation, VCB & 500kW PV", Icons.Default.Transform, SimulationMode.TRANSIENT, MotorAndSubstationTemplates.substation11KvFactorySolarNetMetering()),
            DomainLabModule("HT Panel", "11kV VCB, CT/PT & 50/51", Icons.Default.ElectricalServices, SimulationMode.TRANSIENT, PanelsAndBatteryTemplates.htSwitchgearPanel11Kv()),
            DomainLabModule("LT Panel", "400V 1600A ACB & ATS MCC", Icons.Default.ViewWeek, SimulationMode.TRANSIENT, PanelsAndBatteryTemplates.ltMainSwitchboard400V()),
            DomainLabModule("PFI Panel", "APFC Detuned Cap Bank", Icons.Default.Tune, SimulationMode.TRANSIENT, PanelsAndBatteryTemplates.pfiApfcCapacitorPanel1Ph()),
            DomainLabModule("Battery Bank", "Series 48V, Parallel & 2S2P", Icons.Default.BatteryChargingFull, SimulationMode.TRANSIENT, PanelsAndBatteryTemplates.batteryParallel12VConnection()),
            DomainLabModule("House Wiring", "Meter, RCCB & Sub-Circuits", Icons.Default.Home, SimulationMode.TRANSIENT, HouseAndBoardTemplates.houseSinglePhaseMainWiring()),
            DomainLabModule("Motor Timers", "Star-Delta, DOL, TON/TOF", Icons.Default.Timer, SimulationMode.TRANSIENT, MotorAndSubstationTemplates.starDeltaStarterWithTimer()),
            DomainLabModule("Substations", "33kV/11kV & 11kV/400V SWG", Icons.Default.Power, SimulationMode.TRANSIENT, MotorAndSubstationTemplates.primarySubstation33To11Kv()),
            DomainLabModule("AC Dist. Board", "1φ MDB & 3φ SMDB Panels", Icons.Default.GridView, SimulationMode.TRANSIENT, HouseAndBoardTemplates.threePhaseCommercialSmdb()),
            DomainLabModule("DC Combiner", "PV Fuses, Diodes & SPD", Icons.Default.SolarPower, SimulationMode.TRANSIENT, HouseAndBoardTemplates.solar4StringDcCombinerBox()),
            DomainLabModule("BBT Busway", "1600A Busbar & Tap-Offs", Icons.Default.LinearScale, SimulationMode.TRANSIENT, CircuitTemplates.bbtFactoryDistribution()),
            DomainLabModule("BESS Container", "MWh Container, PCS, PV & Gen", Icons.Default.BatteryChargingFull, SimulationMode.TRANSIENT, CircuitTemplates.bessContainerUtilitySystem()),
            DomainLabModule("BESS Cabinet", "Modular Rack, PV & PCS", Icons.Default.ViewModule, SimulationMode.TRANSIENT, CircuitTemplates.bessCabinetCommercialSystem()),
            DomainLabModule("Analog & Bode", "RC/RLC Filters & Op-Amps", Icons.Default.GraphicEq, SimulationMode.AC_FREQUENCY, CircuitTemplates.rcLowPassFilter()),
            DomainLabModule("Power Converters", "Buck, Boost, DAB & LLC", Icons.Default.Transform, SimulationMode.DC_OPERATING_POINT, CircuitTemplates.dcDcConverterLab()),
            DomainLabModule("Inverters", "Pure-Sine 230VAC Off-Grid", Icons.Default.Bolt, SimulationMode.TRANSIENT, CircuitTemplates.inverterAcLoadLab()),
            DomainLabModule("Motors", "DC/AC Torque & RPM", Icons.Default.SettingsInputComponent, SimulationMode.TRANSIENT, CircuitTemplates.dcMotorDrive()),
            DomainLabModule("Solar PV", "MPPT & Hybrid Microgrid", Icons.Default.WbSunny, SimulationMode.TRANSIENT, CircuitTemplates.solarBatterySystem()),
            DomainLabModule("Digital Logic", "Gates, Adders & Counters", Icons.Default.Memory, SimulationMode.DIGITAL_LOGIC, CircuitTemplates.digitalHalfAdderLab())
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("home_lazy_list"),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 20.dp)
    ) {
        // Minimal Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.ps_app_icon_fg),
                        contentDescription = "Perfect Simulator Logo",
                        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "Perfect Simulator",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    "v${BuildConfig.VERSION_NAME}",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = labColors.voltagePositive
                                )
                            }
                        }
                        Text(
                            "Circuit Design & MNA Simulation",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { onNavigateRoute("settings") },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("home_settings_btn")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = "Settings")
                }
            }
        }

        // Unified Global Search Bar
        item(key = "home_global_search") {
            OutlinedTextField(
                value = globalQuery,
                onValueChange = { globalQuery = it },
                placeholder = { Text("Search tools, 555, IC, parts, terms...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (globalQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { globalQuery = "" },
                            modifier = Modifier.testTag("home_global_search_clear")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_global_search_input")
            )
        }

        // Instant Global Search Results
        if (globalQuery.isNotBlank()) {
            item(key = "home_search_results") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_results_card")
                ) {
                    if (searchHits.isEmpty()) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                "No matches for \"$globalQuery\"",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Try searching 555, ESP32, Resistor, Bode, Solar, or Ohm",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            val grouped = searchHits.groupBy { it.kind }
                            grouped.entries.forEachIndexed { gIdx, (kind, itemsForKind) ->
                                Text(
                                    text = "${kind.label.uppercase()}S (${itemsForKind.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                                itemsForKind.forEach { hit ->
                                    val icon = when (hit.kind) {
                                        GlobalSearchKind.CALCULATOR -> Icons.Default.Calculate
                                        GlobalSearchKind.CONVERTER -> Icons.Default.SwapHoriz
                                        GlobalSearchKind.TEMPLATE -> Icons.Default.DashboardCustomize
                                        GlobalSearchKind.DICTIONARY -> Icons.AutoMirrored.Filled.MenuBook
                                        GlobalSearchKind.COMPONENT -> Icons.Default.Memory
                                    }
                                    Surface(
                                        onClick = { onOpenSearchHit(hit) },
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("home_search_hit_${hit.key}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = hit.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = hit.subtitle,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                Icons.Default.ChevronRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                if (gIdx < grouped.size - 1) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {

        // Clean Active Workspace Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("home_active_workspace_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "CURRENT WORKSPACE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                activeProject.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${activeProject.components.size} parts • ${activeProject.wires.size} wires • ${activeProject.symbolStandard.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = onOpenDesigner) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Open Studio",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onOpenDesigner,
                            modifier = Modifier.weight(1f).testTag("home_resume_designer_btn")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open Studio", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = { showNewDialog = true },
                            modifier = Modifier.weight(1f).testTag("home_new_project_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Circuit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Minimal 2x3 Quick Launch Grid
        item {
            val calcCount = remember {
                EngineeringCalculators.all.count { it.category != "Electrical Conversions" } + 34
            }
            val convCount = remember {
                ElectricalConversionCalculators.all.count { it.category == "Electrical Conversions" } +
                    ElectricalUnitConverters.categories.size + 2
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickLaunchTile(
                        title = "Templates",
                        subtitle = "${CircuitTemplates.getAllTemplates().size} ready circuits",
                        icon = Icons.Default.DashboardCustomize,
                        tint = labColors.voltagePositive,
                        onClick = onOpenTemplatesGallery,
                        modifier = Modifier.weight(1f).testTag("home_nav_templates")
                    )
                    QuickLaunchTile(
                        title = "Scope & FFT",
                        subtitle = "Waveforms & Bode",
                        icon = Icons.Default.Timeline,
                        tint = labColors.traceChannels[0],
                        onClick = { onNavigateRoute("instruments") },
                        modifier = Modifier.weight(1f).testTag("home_nav_instruments")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickLaunchTile(
                        title = "Calculators",
                        subtitle = "$calcCount engineering tools",
                        icon = Icons.Default.Calculate,
                        tint = labColors.currentFlow,
                        onClick = { onNavigateRoute("calculators") },
                        modifier = Modifier.weight(1f).testTag("home_nav_calculators")
                    )
                    QuickLaunchTile(
                        title = "Converters",
                        subtitle = "$convCount electrical & SI",
                        icon = Icons.Default.SwapHoriz,
                        tint = labColors.voltagePositive,
                        onClick = { onNavigateRoute("converters") },
                        modifier = Modifier.weight(1f).testTag("home_nav_converters")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickLaunchTile(
                        title = "Part Library",
                        subtitle = "${ComponentLibraryRegistry.getAllComponents().size} symbols",
                        icon = Icons.Default.Memory,
                        tint = labColors.logicHigh,
                        onClick = { onNavigateRoute("library") },
                        modifier = Modifier.weight(1f).testTag("home_nav_library")
                    )
                    QuickLaunchTile(
                        title = "Dictionary",
                        subtitle = "${ElectricalDictionary.entries.size} A–Z terms",
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        tint = labColors.warningColor,
                        onClick = { onNavigateRoute("dictionary") },
                        modifier = Modifier.weight(1f).testTag("home_nav_dictionary")
                    )
                }
                val homeContext = LocalContext.current
                val activeJob = remember(activeProject.id) { ClientJobStore.getActiveJob(homeContext) }
                QuickLaunchTile(
                    title = "Client Job Folders",
                    subtitle = if (activeJob != null) {
                        "Active: ${activeJob.jobCode} · ${activeJob.clientName} (${String.format(java.util.Locale.US, "%.0f", activeJob.systemKwp)} kWp)"
                    } else {
                        "Link solar layout, ROI, BOQ, audit & sign-off markups per client"
                    },
                    icon = Icons.Default.FolderShared,
                    tint = MaterialTheme.colorScheme.primary,
                    showChevron = true,
                    onClick = { onOpenToolKey("calc:client_jobs_hub") },
                    modifier = Modifier.fillMaxWidth().testTag("home_nav_client_jobs")
                )
                QuickLaunchTile(
                    title = "Solar Design Tools",
                    subtitle = "21 layout, shade, datasheets, sizing, BESS, BOQ & audit tools",
                    icon = Icons.Default.SolarPower,
                    tint = labColors.warningColor,
                    showChevron = true,
                    onClick = { onOpenToolKey("calc:solar_design_tools_hub") },
                    modifier = Modifier.fillMaxWidth().testTag("home_nav_solar_design_tools")
                )
                QuickLaunchTile(
                    title = "Datasheet Directory",
                    subtitle = "${SolarEquipmentCatalog.panels.size} panels & ${SolarEquipmentCatalog.inverters.size} inverters · SREDA match",
                    icon = Icons.Default.Verified,
                    tint = labColors.currentFlow,
                    showChevron = true,
                    onClick = { onOpenToolKey("calc:solar_datasheet_lab") },
                    modifier = Modifier.fillMaxWidth().testTag("home_nav_datasheet_directory")
                )
                QuickLaunchTile(
                    title = "Report Tools",
                    subtitle = "12 PDF, BOQ, audit, inspection & export tools",
                    icon = Icons.Default.Assessment,
                    tint = labColors.logicHigh,
                    showChevron = true,
                    onClick = { onOpenToolKey("calc:report_tools_hub") },
                    modifier = Modifier.fillMaxWidth().testTag("home_nav_report_tools")
                )
            }
        }

        // Pinned Favorite Tools
        if (favoriteToolKeys.isNotEmpty()) {
            item(key = "pinned_tools_section") {
                val recentTitleMap = remember(recentTools) { recentTools.associate { it.key to it.title } }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.Star,
                                contentDescription = null,
                                tint = labColors.warningColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Pinned Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            "${favoriteToolKeys.size} saved",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("home_pinned_tools_row")
                    ) {
                        items(favoriteToolKeys, key = { it }) { toolKey ->
                            val isConv = toolKey.startsWith("conv:")
                            val label = remember(toolKey, recentTitleMap) {
                                recentTitleMap[toolKey] ?: resolveToolDisplayTitle(toolKey)
                            }
                            Surface(
                                onClick = { onOpenToolKey(toolKey) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .widthIn(min = 148.dp, max = 210.dp)
                                    .testTag("home_fav_tool_${toolKey.substringAfter(':')}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (isConv) Icons.Default.SwapHoriz else Icons.Default.Calculate,
                                        contentDescription = null,
                                        tint = labColors.warningColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isConv) "Converter" else "Calculator",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Tools History
        if (recentTools.isNotEmpty()) {
            item(key = "recent_tools_section") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Recent Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            onClick = onClearRecentTools,
                            modifier = Modifier.testTag("home_clear_recent_tools_btn")
                        ) { Text("Clear") }
                    }
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("home_recent_tools_row")
                    ) {
                        items(recentTools.take(8), key = { it.key }) { rec ->
                            AssistChip(
                                onClick = { onOpenToolKey(rec.key) },
                                label = {
                                    Text(
                                        text = rec.title,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (rec.key.startsWith("conv:")) Icons.Default.SwapHoriz else Icons.Default.Calculate,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                modifier = Modifier.testTag("home_recent_tool_${rec.key.substringAfter(':')}")
                            )
                        }
                    }
                }
            }
        }

        // Featured Quick-Start Labs
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Quick-Start Labs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = onOpenTemplatesGallery) { Text("All ${CircuitTemplates.getAllTemplates().size}") }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(domainModules) { mod ->
                    Surface(
                        onClick = { onOpenTemplate(mod.template, mod.mode) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(172.dp).testTag("domain_module_${mod.title}")
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(mod.icon, contentDescription = null, tint = labColors.voltagePositive, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(mod.mode.shortName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = labColors.currentFlow, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(mod.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(mod.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // Recent Circuits
        if (recentProjects.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Recent Circuits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { onNavigateRoute("projects") }) { Text("Files") }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        val shown = recentProjects.take(4)
                        shown.forEachIndexed { idx, proj ->
                            Surface(
                                onClick = { onOpenProject(proj) },
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${proj.folder} • ${proj.components.size} parts",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            if (idx < shown.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
        } // end else (dashboard when globalQuery blank)
    }

    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Create New Circuit") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("new_project_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNewDialog = false
                        onNewBlankProject(newName)
                    },
                    modifier = Modifier.testTag("confirm_new_project_btn")
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun QuickLaunchTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showChevron: Boolean = false
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (showChevron) {
                Icon(
                    Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private fun resolveToolDisplayTitle(toolKey: String): String {
    val id = toolKey.substringAfter(':')
    return when (id) {
        "client_jobs_hub" -> "Client Job Folders"
        "report_tools_hub" -> "Report Tools"
        "solar_design_tools_hub" -> "Solar Design Tools"
        "rcc_solar_layout_lab" -> "RCC Roof Layout & Shade"
        "substation_protection_lab" -> "Substation & Protection Relay"
        "bess_dispatch_lab" -> "Dynamic BESS Peak Shaving"
        "solar_boq_tender_lab" -> "Automated Tender BOQ Pricing"
        "site_inspection_inspector_lab" -> "Site Photo Tag & Voice Inspector"
        "scada_telemetry_lab" -> "IEC 61850 & Modbus SCADA"
        "cloud_sync_markup_lab" -> "Project Review & PDF Sign-Off"
        "solar_3d_rooftop_lab" -> "3D Rooftop Solar Heatmap"
        "thermal_drone_inspector_lab" -> "Thermal Drone Thermography"
        "bd_solar_shadow_lab" -> "BD Solar Shadow & Weather"
        "solar_datasheet_lab" -> "PV & Inverter Datasheets"
        "solar_boq_lab" -> "Solar BOQ & Proposal PDF"
        "solar_audit_lab" -> "Site Audit & Commissioning"
        "dc_combiner_spd_lab" -> "DC Combiner, SPD & Earth"
        "battery_bess_catalog_lab" -> "Battery & BESS Catalog"
        "ev_charger_lab" -> "EV Charger & Site DLM"
        "solar_pump_lab" -> "Solar Pump & VFD MPPT"
        "iec_reference_lab" -> "IEC / NEC Quick Tables"
        "mppt_lab" -> "MPPT & Solar Tracking"
        "lighting_protection_lab" -> "Lighting & TCC Protection"
        "three_phase_unbalance_lab" -> "3φ Unbalance & Neutral"
        "busbar_tray_lab" -> "Busbar & Cable Tray"
        "generator_ats_ups_lab" -> "Gen, ATS & UPS"
        "earthing_fault_lightning_lab" -> "Earthing, Lightning & Fault"
        "apfc_reactor_lab" -> "APFC & Detuned Reactor"
        "rlc_transient_lab" -> "RC, RL & RLC Transient"
        "motor_vfd_cable_lab" -> "Motor, VFD & Cable"
        "buck_boost_battery_lab" -> "Buck, Boost & Battery"
        "power_ldo_thermal_lab" -> "Zener, LDO & Thermal"
        "smd_decoder_lab" -> "SMD Cap, Ind & Fuse"
        "analog_555_led_opamp_lab" -> "555, LED & Op-Amp Lab"
        "ic_pinout_lab" -> "IC Pinout Viewer"
        "thd_spectrum_lab" -> "THD & Spectrum"
        "bode_plot_lab" -> "Bode Response"
        "pcb_gerber_lab" -> "PCB Netlist & Gerber"
        "monte_carlo_lab" -> "Monte Carlo"
        "transformer_design_lab" -> "Transformer Lab"
        "ipc_2221_trace_lab" -> "PCB Trace Width"
        "analog_filter_lab" -> "Analog Filter Design"
        "resistor_code_lab" -> "Resistor Color & SMD"
        "bjt_bias_lab" -> "BJT Bias & Load Line"
        "tx_line_match_lab" -> "Tx Line & Z-Match"
        "bess_lab" -> "BESS Sizing & PCS"
        "solar_roi_lab" -> "Solar PV ROI"
        "load_lab" -> "Load & Bill Calc"
        "special_wire_gauge" -> "Wire Gauge (AWG)"
        "special_ac_wave" -> "AC RMS / Peak / Avg"
        else -> {
            if (toolKey.startsWith("conv:unit_")) {
                val catId = id.removePrefix("unit_")
                ElectricalUnitConverters.categories.firstOrNull { it.id == catId }?.title ?: catId
            } else {
                EngineeringCalculators.all.firstOrNull { it.id == id }?.title?.removeSuffix(" Calculator")
                    ?: ElectricalConversionCalculators.all.firstOrNull { it.id == id }?.title?.removeSuffix(" Calculator")
                    ?: id.replace('_', ' ').replaceFirstChar { it.uppercase() }
            }
        }
    }
}
