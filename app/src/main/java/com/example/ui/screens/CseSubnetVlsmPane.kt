package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.CseNetworkingEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.roundToInt

private data class VlsmReqRow(val id: Int, val name: String, val hostsText: String)

@Composable
fun CseSubnetVlsmPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var ipText by remember { mutableStateOf("192.168.10.0") }
    var prefixSlider by remember { mutableFloatStateOf(24f) }
    val prefix = prefixSlider.roundToInt().coerceIn(0, 32)
    var showVlsm by remember { mutableStateOf(false) }

    var vlsmRows by remember {
        mutableStateOf(
            listOf(
                VlsmReqRow(1, "HQ LAN", "110"),
                VlsmReqRow(2, "Servers", "45"),
                VlsmReqRow(3, "Wi-Fi", "26"),
                VlsmReqRow(4, "WAN P2P", "2")
            )
        )
    }
    var nextRowId by remember { mutableIntStateOf(5) }

    val subnet = remember(ipText, prefix) { CseNetworkingEngine.analyzeSubnet(ipText, prefix) }
    val allocations = remember(ipText, prefix, vlsmRows) {
        val parsed = vlsmRows.mapNotNull { row ->
            val h = row.hostsText.trim().toLongOrNull()
            if (h != null && h > 0L) row.name to h else null
        }
        CseNetworkingEngine.allocateVlsm(ipText, prefix, parsed)
    }

    LaunchedEffect(subnet, allocations, showVlsm) {
        if (subnet != null) {
            val rows = mutableListOf(
                "Input" to "${subnet.ipAddress}/${subnet.prefixLength}",
                "Network" to subnet.networkAddress,
                "Broadcast" to subnet.broadcastAddress,
                "Usable Range" to "${subnet.firstUsableHost} – ${subnet.lastUsableHost}",
                "Subnet Mask" to subnet.subnetMask,
                "Wildcard Mask" to subnet.wildcardMask,
                "Usable Hosts" to CseNetworkingEngine.formatCompactCount(subnet.usableHosts),
                "Class / Scope" to "${subnet.ipClass} • ${subnet.scopeLabel}"
            )
            if (showVlsm) {
                allocations.forEach { a ->
                    rows += "VLSM ${a.name}" to "${a.networkAddress}/${a.prefixLength} (${a.usableHosts} hosts)"
                }
            }
            onReportSnapshot(rows, "Usable Hosts = 2^(32 - CIDR) - 2  |  Network = IP AND Mask")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
            .testTag("cse_subnet_vlsm_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !showVlsm,
                onClick = { showVlsm = false },
                label = { Text("CIDR Analyzer", maxLines = 1) },
                modifier = Modifier.testTag("subnet_mode_cidr_chip")
            )
            FilterChip(
                selected = showVlsm,
                onClick = { showVlsm = true },
                label = { Text("VLSM Planner", maxLines = 1) },
                modifier = Modifier.testTag("subnet_mode_vlsm_chip")
            )
            listOf(
                "192.168.1.0/24" to ("192.168.1.0" to 24),
                "192.168.100.0/26" to ("192.168.100.0" to 26),
                "10.0.0.0/16" to ("10.0.0.0" to 16),
                "10.10.0.0/20" to ("10.10.0.0" to 20),
                "172.16.0.0/22" to ("172.16.0.0" to 22),
                "203.0.113.0/28" to ("203.0.113.0" to 28),
                "10.1.1.0/30" to ("10.1.1.0" to 30)
            ).forEach { (label, pair) ->
                AssistChip(
                    onClick = {
                        ipText = pair.first
                        prefixSlider = pair.second.toFloat()
                    },
                    label = { Text(label, fontFamily = JetBrainsMonoFontFamily, maxLines = 1) }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ipText,
                        onValueChange = { ipText = it },
                        label = { Text("IPv4 Address") },
                        singleLine = true,
                        isError = subnet == null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f).testTag("subnet_ip_input")
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "/$prefix",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        )
                    }
                }
                Slider(
                    value = prefixSlider,
                    onValueChange = { prefixSlider = it },
                    valueRange = 0f..32f,
                    steps = 31,
                    modifier = Modifier.fillMaxWidth().testTag("subnet_prefix_slider")
                )
            }
        }

        if (subnet == null) {
            Text(
                text = "Enter a valid IPv4 address (e.g. 192.168.10.0).",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium
            )
        } else if (!showVlsm) {
            // CIDR Summary Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("subnet_result_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${subnet.networkAddress}/${subnet.prefixLength}",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                subnet.scopeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    SubnetKvRow("Usable Hosts", CseNetworkingEngine.formatCompactCount(subnet.usableHosts), labColors.logicHigh)
                    SubnetKvRow("Total Addresses", CseNetworkingEngine.formatCompactCount(subnet.totalAddresses))
                    SubnetKvRow("First Usable", subnet.firstUsableHost)
                    SubnetKvRow("Last Usable", subnet.lastUsableHost)
                    SubnetKvRow("Broadcast", subnet.broadcastAddress)
                    SubnetKvRow("Subnet Mask", subnet.subnetMask)
                    SubnetKvRow("Wildcard Mask", subnet.wildcardMask)
                    SubnetKvRow("IP Class", subnet.ipClass)
                    SubnetKvRow("Hex / Decimal", "${subnet.ipHex} • ${subnet.ipDecimal}")
                }
            }

            // Binary Bit Breakdown Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("32-Bit Binary View", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    Text("IP:   ${subnet.ipBinary}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily)
                    Text("Mask: ${subnet.maskBinary}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.primary)
                    Text("Net:  ${subnet.networkBinary}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = labColors.logicHigh)
                    Text(
                        "Network bits: $prefix  •  Host bits: ${32 - prefix}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // VLSM Planner Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("vlsm_planner_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Subnet Host Requirements", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        FilledTonalButton(
                            onClick = {
                                vlsmRows = vlsmRows + VlsmReqRow(nextRowId, "LAN $nextRowId", "14")
                                nextRowId++
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("vlsm_add_row_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }
                    vlsmRows.forEach { row ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = row.name,
                                onValueChange = { v ->
                                    vlsmRows = vlsmRows.map { if (it.id == row.id) it.copy(name = v) else it }
                                },
                                label = { Text("Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1.3f)
                            )
                            OutlinedTextField(
                                value = row.hostsText,
                                onValueChange = { v ->
                                    vlsmRows = vlsmRows.map { if (it.id == row.id) it.copy(hostsText = v.filter { ch -> ch.isDigit() }) else it }
                                },
                                label = { Text("Hosts") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(0.9f)
                            )
                            IconButton(
                                onClick = { if (vlsmRows.size > 1) vlsmRows = vlsmRows.filterNot { it.id == row.id } }
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Remove subnet row")
                            }
                        }
                    }
                }
            }

            allocations.forEach { alloc ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (alloc.overflow) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, if (alloc.overflow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(alloc.name, fontWeight = FontWeight.Bold)
                            Text(
                                "${alloc.networkAddress}/${alloc.prefixLength}",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = if (alloc.overflow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            "Range: ${alloc.firstUsable} – ${alloc.lastUsable}  |  Bcast: ${alloc.broadcastAddress}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                        Text(
                            "Mask: ${alloc.subnetMask}  •  Usable: ${alloc.usableHosts} (need ${alloc.requiredHosts}, unused ${alloc.wastedHosts})" +
                                if (alloc.overflow) " • EXCEEDS BASE PREFIX" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (alloc.overflow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SubnetKvRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                color = valueColor
            )
            CopyIconButton(
                textToCopy = value,
                contentDescription = "Copy $label"
            )
        }
    }
}
