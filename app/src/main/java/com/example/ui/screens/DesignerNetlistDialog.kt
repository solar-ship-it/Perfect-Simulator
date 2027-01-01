package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AltRoute
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.storage.SpiceNetlistCodec
import com.example.domain.model.CircuitProject
import com.example.simulation.DrcAutoFixEngine
import com.example.simulation.DrcSeverity
import com.example.simulation.SimulationConfig
import com.example.simulation.SimulationResult
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import com.example.ui.viewmodel.SimulatorUiState

@Composable
fun DesignerNetlistDialog(
    uiState: SimulatorUiState,
    onDismiss: () -> Unit,
    onSelectComponent: (String) -> Unit,
    onAutoRouteWires: () -> Unit,
    onAutoRenumber: () -> Unit,
    onAutoFixAllDrc: () -> Unit,
    onShareSpice: () -> Unit,
    onCopiedSpice: () -> Unit
) {
    val labColors = LocalLabColors.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Nodes & Rails, 1 = SPICE .cir
    var nodeFilter by remember { mutableStateOf("") }

    val project: CircuitProject = uiState.activeProject
    val sheetId: String = uiState.activeSheetId
    val simResult: SimulationResult? = uiState.simulationResult
    val simConfig: SimulationConfig = uiState.simConfig

    val nodeSummaries = remember(project, sheetId, simResult) {
        DrcAutoFixEngine.buildNodeSummaries(project, sheetId, simResult)
    }
    val filteredNodes = remember(nodeSummaries, nodeFilter) {
        val q = nodeFilter.trim()
        if (q.isEmpty()) nodeSummaries
        else nodeSummaries.filter { node ->
            node.displayLabel.contains(q, ignoreCase = true) ||
                node.connectedPins.any {
                    it.refDes.contains(q, ignoreCase = true) || it.pinName.contains(q, ignoreCase = true)
                }
        }
    }
    val spiceText = remember(project, simConfig, sheetId) {
        SpiceNetlistCodec.exportToSpice(project, simConfig, sheetId)
    }
    val fixableDrcCount = remember(uiState.drcIssues) {
        uiState.drcIssues.count { it.fixActionId != null }
    }
    val wireCount = remember(project, sheetId) {
        project.wires.count { it.sheetId == sheetId }
    }
    val compCount = remember(project, sheetId) {
        project.components.count { it.sheetId == sheetId }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .widthIn(min = 280.dp, max = 480.dp)
                .padding(16.dp)
                .testTag("designer_netlist_dialog")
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
                            "Netlist & DRC Tools",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "${nodeSummaries.size} nodes • $compCount parts • $wireCount wires",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = labColors.voltagePositive
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close netlist inspector")
                    }
                }

                // Quick Netlist & DRC Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Nodes & Rails (${nodeSummaries.size})") },
                        modifier = Modifier.testTag("netlist_tab_nodes")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("SPICE .cir") },
                        modifier = Modifier.testTag("netlist_tab_spice")
                    )
                    if (fixableDrcCount > 0) {
                        AssistChip(
                            onClick = onAutoFixAllDrc,
                            leadingIcon = {
                                Icon(
                                    Icons.Default.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Fix All ($fixableDrcCount)") },
                            modifier = Modifier.testTag("netlist_fix_all_drc_btn")
                        )
                    }
                }

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = nodeFilter,
                        onValueChange = { nodeFilter = it },
                        placeholder = { Text("Filter by node, rail, or RefDes (e.g. R1, VCC)...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("netlist_node_search_input")
                    )

                    if (filteredNodes.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "No active netlist nodes match \"$nodeFilter\".",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 280.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredNodes, key = { it.nodeIndex }) { node ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("netlist_node_card_${node.nodeIndex}")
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
                                            Text(
                                                text = node.displayLabel,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                color = if (node.isGround) labColors.logicHigh else MaterialTheme.colorScheme.primary
                                            )
                                            val vText = node.voltageV?.let {
                                                "${String.format(java.util.Locale.US, "%.2f", it)} V"
                                            } ?: "${node.wireCount} wire(s)"
                                            Text(
                                                text = vText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = if (node.voltageV != null) labColors.voltagePositive else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            node.connectedPins.forEach { pinRef ->
                                                AssistChip(
                                                    onClick = {
                                                        onSelectComponent(pinRef.componentId)
                                                        onDismiss()
                                                    },
                                                    label = {
                                                        Text(
                                                            "${pinRef.refDes}.${pinRef.pinId}",
                                                            fontFamily = JetBrainsMonoFontFamily,
                                                            maxLines = 1
                                                        )
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onAutoRouteWires,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("netlist_autoroute_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.AltRoute, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Auto-Route", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = onAutoRenumber,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("netlist_renumber_btn")
                        ) {
                            Icon(Icons.Default.FormatListNumbered, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Renumber", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 160.dp, max = 280.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(12.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = spiceText,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                modifier = Modifier.testTag("netlist_spice_preview_text")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(spiceText))
                                onCopiedSpice()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("netlist_copy_spice_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy .cir", maxLines = 1)
                        }
                        Button(
                            onClick = onShareSpice,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("netlist_share_spice_btn")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export .cir", maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
