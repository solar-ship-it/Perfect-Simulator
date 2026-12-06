package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.CircuitProject
import com.example.domain.registry.CircuitTemplates
import com.example.domain.registry.ComponentLibraryRegistry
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
    onNavigateRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var showNewDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("Power Lab Circuit") }

    val domainModules = remember {
        listOf(
            DomainLabModule("Electrical & Analog", "RC/RLC filters, Bode & Op-Amps", Icons.Default.GraphicEq, SimulationMode.AC_FREQUENCY, CircuitTemplates.rcLowPassFilter()),
            DomainLabModule("Power Electronics", "Bridge rectifiers & MOSFET PWM", Icons.Default.Bolt, SimulationMode.TRANSIENT, CircuitTemplates.fullWaveBridgeRectifier()),
            DomainLabModule("Electrical Machines", "DC/AC motors, torque & RPM", Icons.Default.SettingsInputComponent, SimulationMode.TRANSIENT, CircuitTemplates.dcMotorDrive()),
            DomainLabModule("Renewable Energy", "Solar PV, MPPT & BESS storage", Icons.Default.WbSunny, SimulationMode.TRANSIENT, CircuitTemplates.solarBatterySystem()),
            DomainLabModule("Digital Logic", "Gates, flip-flops & logic probes", Icons.Default.Memory, SimulationMode.DIGITAL_LOGIC, CircuitTemplates.digitalHalfAdderLab()),
            DomainLabModule("Semiconductors", "Zener, diodes, BJT & LED labs", Icons.Default.DeveloperBoard, SimulationMode.DC_OPERATING_POINT, CircuitTemplates.zenerRegulatorLed())
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(vertical = 16.dp)
    ) {
        // Hero Engineering Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    MaterialTheme.colorScheme.surfaceVariant
                                )
                            )
                        )
                        .padding(18.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ps_app_icon_fg),
                                contentDescription = "Perfect Simulator Logo",
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                            )
                            Column {
                                Text("Perfect Simulator", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "MNA Nonlinear Solver • ${ComponentLibraryRegistry.getAllComponents().size}+ Components • 28 Calculators",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = labColors.voltagePositive
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { showNewDialog = true },
                                modifier = Modifier.weight(1f).testTag("home_new_project_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("New Circuit")
                            }
                            FilledTonalButton(
                                onClick = onOpenDesigner,
                                modifier = Modifier.weight(1f).testTag("home_resume_designer_btn")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Canvas")
                            }
                        }
                    }
                }
            }
        }

        // Active Workspace Card
        item {
            Card(
                onClick = onOpenDesigner,
                modifier = Modifier.fillMaxWidth().testTag("home_active_workspace_card")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("ACTIVE WORKSPACE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text(activeProject.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "${activeProject.components.size} components • ${activeProject.wires.size} wires • ${activeProject.symbolStandard.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ArrowForward, contentDescription = "Open Designer", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Integrated Simulator Modules
        item {
            Text("Engineering Simulation Labs", style = MaterialTheme.typography.titleLarge)
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(domainModules) { mod ->
                    Card(
                        onClick = { onOpenTemplate(mod.template, mod.mode) },
                        modifier = Modifier.width(210.dp).testTag("domain_module_${mod.title}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(mod.icon, contentDescription = null, tint = labColors.voltagePositive)
                            Text(mod.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(mod.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                            Text(mod.mode.shortName, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelSmall, color = labColors.currentFlow)
                        }
                    }
                }
            }
        }

        // Quick Tools Row
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ElevatedCard(
                    onClick = { onNavigateRoute("instruments") },
                    modifier = Modifier.weight(1f).testTag("home_nav_instruments")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.ShowChart, contentDescription = null, tint = labColors.traceChannels[0])
                        Text("Oscilloscope & FFT", fontWeight = FontWeight.SemiBold)
                        Text("4-CH Scope, Bode, Meters", style = MaterialTheme.typography.labelSmall)
                    }
                }
                ElevatedCard(
                    onClick = { onNavigateRoute("calculators") },
                    modifier = Modifier.weight(1f).testTag("home_nav_calculators")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(Icons.Default.Calculate, contentDescription = null, tint = labColors.currentFlow)
                        Text("28 Calculators", fontWeight = FontWeight.SemiBold)
                        Text("Cable, Solar, Motor, RLC", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }

        // Recent Projects
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Projects & Templates", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onNavigateRoute("projects") }) { Text("View All") }
            }
        }

        items(recentProjects.take(5), key = { it.id }) { proj ->
            Card(
                onClick = { onOpenProject(proj) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(proj.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${proj.folder} • ${proj.components.size} parts • ${proj.wires.size} wires",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Default.ChevronRight, contentDescription = null)
                }
            }
        }
    }

    if (showNewDialog) {
        AlertDialog(
            onDismissRequest = { showNewDialog = false },
            title = { Text("Create New Circuit Project") },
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
