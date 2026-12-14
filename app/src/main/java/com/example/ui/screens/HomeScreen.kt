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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.domain.calculators.ElectricalConversionCalculators
import com.example.domain.calculators.ElectricalUnitConverters
import com.example.domain.calculators.EngineeringCalculators
import com.example.domain.model.CircuitProject
import com.example.domain.reference.ElectricalDictionary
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

    val domainModules = remember {
        listOf(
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
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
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
                                overflow = TextOverflow.Ellipsis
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
                            Text("Open Studio", maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = { showNewDialog = true },
                            modifier = Modifier.weight(1f).testTag("home_new_project_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Circuit", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Minimal 2x3 Quick Launch Grid
        item {
            val calcCount = remember {
                EngineeringCalculators.all.count { it.category != "Electrical Conversions" } + 3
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
                                Text(mod.mode.shortName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = labColors.currentFlow)
                            }
                            Text(mod.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(mod.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    modifier: Modifier = Modifier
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
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
