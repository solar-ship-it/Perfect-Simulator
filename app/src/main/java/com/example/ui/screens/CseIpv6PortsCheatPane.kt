package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.CidrCheatEntry
import com.example.domain.calculators.CseNetworkingEngine
import com.example.domain.calculators.Ipv6PortsEngine
import com.example.domain.calculators.NetworkPortEntry
import com.example.domain.calculators.PortProtocol
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.roundToInt

private enum class Ipv6PortsTab(val label: String, val tag: String) {
    IPV6("IPv6 Subnet", "ipv6_tab_subnet"),
    CIDR("CIDR Sheet", "ipv6_tab_cidr"),
    PORTS("TCP/UDP Ports", "ipv6_tab_ports")
}

@Composable
fun CseIpv6PortsCheatPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var activeTab by rememberSaveable { mutableStateOf(Ipv6PortsTab.IPV6) }

    // IPv6 state
    var ipText by rememberSaveable { mutableStateOf("2001:db8:abcd::1") }
    var prefixSlider by rememberSaveable { mutableFloatStateOf(48f) }
    val prefix = prefixSlider.roundToInt().coerceIn(0, 128)
    var splitOffset by rememberSaveable { mutableIntStateOf(4) }

    // CIDR Cheat Sheet state
    var cidrQuery by rememberSaveable { mutableStateOf("") }
    var expandedPrefix by rememberSaveable { mutableStateOf<Int?>(24) }

    // Ports state
    var portQuery by rememberSaveable { mutableStateOf("") }
    var selectedProto by rememberSaveable { mutableStateOf(PortProtocol.ALL) }

    val ipv6Info = remember(ipText, prefix) { Ipv6PortsEngine.analyzeIpv6(ipText, prefix) }
    val splitTarget = remember(prefix, splitOffset) {
        (prefix + splitOffset).coerceIn((prefix + 1).coerceAtMost(128), 128)
    }
    val splitSamples = remember(ipText, prefix, splitTarget) {
        if (prefix < 128) Ipv6PortsEngine.splitIpv6Subnets(ipText, prefix, splitTarget, maxSamples = 8) else emptyList()
    }

    val filteredCidr = remember(cidrQuery) {
        val q = cidrQuery.trim()
        if (q.isEmpty()) Ipv6PortsEngine.cidrCheatSheet
        else Ipv6PortsEngine.cidrCheatSheet.filter { entry ->
            "/${entry.prefix}".contains(q, ignoreCase = true) ||
                entry.subnetMask.contains(q, ignoreCase = true) ||
                entry.wildcardMask.contains(q, ignoreCase = true) ||
                entry.classCEquivalent.contains(q, ignoreCase = true)
        }
    }

    val filteredPorts = remember(portQuery, selectedProto) {
        val q = portQuery.trim()
        Ipv6PortsEngine.wellKnownPorts.filter { entry ->
            val protoMatch = when (selectedProto) {
                PortProtocol.ALL -> true
                PortProtocol.TCP -> entry.protocol == PortProtocol.TCP || entry.protocol == PortProtocol.BOTH
                PortProtocol.UDP -> entry.protocol == PortProtocol.UDP || entry.protocol == PortProtocol.BOTH
                PortProtocol.BOTH -> entry.protocol == PortProtocol.BOTH
            }
            val textMatch = q.isEmpty() ||
                entry.port.toString().contains(q) ||
                entry.service.contains(q, ignoreCase = true) ||
                entry.category.contains(q, ignoreCase = true) ||
                entry.description.contains(q, ignoreCase = true)
            protoMatch && textMatch
        }
    }

    LaunchedEffect(activeTab, ipv6Info, splitSamples, splitTarget, filteredCidr, filteredPorts, selectedProto) {
        when (activeTab) {
            Ipv6PortsTab.IPV6 -> {
                if (ipv6Info != null) {
                    val rows = mutableListOf(
                        "Input Address" to "${ipv6Info.inputAddress}/${ipv6Info.prefixLength}",
                        "Address Type" to ipv6Info.addressType,
                        "Compressed Network" to "${ipv6Info.networkCompressed}/${ipv6Info.prefixLength}",
                        "Expanded Input" to ipv6Info.expandedAddress,
                        "Network Start (Full)" to ipv6Info.networkExpanded,
                        "Last Address (Full)" to ipv6Info.lastAddressExpanded,
                        "Last Address (Short)" to ipv6Info.lastAddressCompressed,
                        "Total Addresses" to ipv6Info.totalAddressesText,
                        "/64 Subnets" to ipv6Info.slash64CountText,
                        "Reverse DNS PTR" to ipv6Info.reverseDnsPtr,
                        "Prefix Bit Split" to ipv6Info.binaryPrefixHint
                    )
                    splitSamples.forEachIndexed { idx, s ->
                        rows += "Child Subnet #${idx + 1} (/$splitTarget)" to s
                    }
                    onReportSnapshot(rows, "IPv6 Total = 2^(128 - prefix)  |  /64 Count = 2^(64 - prefix)")
                }
            }
            Ipv6PortsTab.CIDR -> {
                val rows = filteredCidr.map { entry ->
                    "/${entry.prefix} (${entry.classCEquivalent})" to
                        "${entry.subnetMask}  |  WC: ${entry.wildcardMask}  |  Usable: ${CseNetworkingEngine.formatCompactCount(entry.usableHosts)}"
                }
                onReportSnapshot(rows, "IPv4 Usable Hosts = max(2^(32 - prefix) - 2, 0)")
            }
            Ipv6PortsTab.PORTS -> {
                val rows = filteredPorts.map { entry ->
                    val enc = if (entry.isEncrypted) " [TLS/Encrypted]" else ""
                    "${entry.port}/${entry.protocol.label} — ${entry.service}$enc" to
                        "${entry.category}: ${entry.description}"
                }
                onReportSnapshot(rows, "TCP/UDP Well-Known & Registered Ports Reference (${selectedProto.label})")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("cse_ipv6_ports_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned tab selector outside scroll containers so switching tabs works at any scroll depth.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Ipv6PortsTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag(tab.tag)
                )
            }
        }

        when (activeTab) {
            Ipv6PortsTab.IPV6 -> Ipv6SubnetSection(
                ipText = ipText,
                onIpTextChange = { ipText = it },
                prefixSlider = prefixSlider,
                onPrefixSliderChange = { prefixSlider = it },
                prefix = prefix,
                ipv6Info = ipv6Info,
                splitOffset = splitOffset,
                onSplitOffsetChange = { splitOffset = it },
                splitTarget = splitTarget,
                splitSamples = splitSamples,
                modifier = Modifier.weight(1f)
            )
            Ipv6PortsTab.CIDR -> CidrCheatSheetSection(
                query = cidrQuery,
                onQueryChange = { cidrQuery = it },
                entries = filteredCidr,
                expandedPrefix = expandedPrefix,
                onToggleExpand = { p -> expandedPrefix = if (expandedPrefix == p) null else p },
                modifier = Modifier.weight(1f)
            )
            Ipv6PortsTab.PORTS -> PortsDirectorySection(
                query = portQuery,
                onQueryChange = { portQuery = it },
                selectedProto = selectedProto,
                onSelectProto = { selectedProto = it },
                entries = filteredPorts,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun Ipv6SubnetSection(
    ipText: String,
    onIpTextChange: (String) -> Unit,
    prefixSlider: Float,
    onPrefixSliderChange: (Float) -> Unit,
    prefix: Int,
    ipv6Info: com.example.domain.calculators.Ipv6SubnetInfo?,
    splitOffset: Int,
    onSplitOffsetChange: (Int) -> Unit,
    splitTarget: Int,
    splitSamples: List<String>,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "2001:db8::/32" to ("2001:db8::" to 32f),
                "2001:db8:cafe::/48" to ("2001:db8:cafe::" to 48f),
                "fd00::/56" to ("fd00::" to 56f),
                "fd12:3456:789a::/48" to ("fd12:3456:789a::" to 48f),
                "fe80::/64" to ("fe80::1" to 64f),
                "ff02::1/128" to ("ff02::1" to 128f),
                "::ffff:0:0/96" to ("::ffff:192.0.2.1" to 96f),
                "::1/128" to ("::1" to 128f)
            ).forEach { (label, pair) ->
                AssistChip(
                    onClick = {
                        onIpTextChange(pair.first)
                        onPrefixSliderChange(pair.second)
                    },
                    label = { Text(label, fontFamily = JetBrainsMonoFontFamily, maxLines = 1) }
                )
            }
        }

        // Input card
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
                        onValueChange = onIpTextChange,
                        label = { Text("IPv6 Address") },
                        singleLine = true,
                        isError = ipv6Info == null,
                        supportingText = if (ipv6Info == null) {
                            { Text("Enter a valid RFC 5952 IPv6 address") }
                        } else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ipv6_addr_input")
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
                    onValueChange = onPrefixSliderChange,
                    valueRange = 0f..128f,
                    modifier = Modifier.testTag("ipv6_prefix_slider")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("/0", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Prefix: $prefix net • ${128 - prefix} host bits", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("/128", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        if (ipv6Info != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ipv6_result_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "IPv6 Network Summary",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = ipv6Info.addressType,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile(
                            label = "Total Addresses",
                            value = ipv6Info.totalAddressesText,
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        StatTile(
                            label = "/64 Subnets",
                            value = ipv6Info.slash64CountText,
                            accent = labColors.logicHigh,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    MonoDetailRow("Compressed Network", "${ipv6Info.networkCompressed}/${ipv6Info.prefixLength}")
                    MonoDetailRow("Expanded Input", ipv6Info.expandedAddress)
                    MonoDetailRow("Network Start", ipv6Info.networkExpanded)
                    MonoDetailRow("Last Address (Short)", ipv6Info.lastAddressCompressed)
                    MonoDetailRow("Last Address (Full)", ipv6Info.lastAddressExpanded)
                    MonoDetailRow("Reverse DNS PTR", ipv6Info.reverseDnsPtr)
                    MonoDetailRow("Binary Hint", ipv6Info.binaryPrefixHint)
                }
            }

            if (prefix < 128) {
                val offsetOptions = remember(prefix) {
                    buildList {
                        add(1)
                        add(4)
                        add(8)
                        if (prefix < 64 && (64 - prefix) !in this) add(64 - prefix)
                        if (prefix < 120 && (120 - prefix) !in this && size < 5) add(120 - prefix)
                    }.filter { prefix + it <= 128 }.sorted().distinct()
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Subnet Splitter (/${prefix} → /$splitTarget)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            offsetOptions.forEach { off ->
                                val target = prefix + off
                                FilterChip(
                                    selected = splitTarget == target,
                                    onClick = { onSplitOffsetChange(off) },
                                    label = {
                                        Text(
                                            text = if (target == 64) "/64 (+$off)" else "/$target (+$off)",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            maxLines = 1
                                        )
                                    }
                                )
                            }
                        }
                        if (splitSamples.isNotEmpty()) {
                            splitSamples.forEachIndexed { idx, sub ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "#${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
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
}

@Composable
private fun CidrCheatSheetSection(
    query: String,
    onQueryChange: (String) -> Unit,
    entries: List<CidrCheatEntry>,
    expandedPrefix: Int?,
    onToggleExpand: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Filter /24, 255.255.255.0, wildcard...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear filter")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cidr_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("CIDR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(46.dp))
            Text("Mask / Wildcard", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            Text("Usable", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("cidr_cheat_list"),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(entries, key = { it.prefix }) { entry ->
                val isExpanded = expandedPrefix == entry.prefix
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isExpanded) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { onToggleExpand(entry.prefix) }
                        .testTag("cidr_row_${entry.prefix}")
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.width(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 6.dp)) {
                                    Text(
                                        text = "/${entry.prefix}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.subnetMask,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "WC: ${entry.wildcardMask} • ${entry.classCEquivalent}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CseNetworkingEngine.formatCompactCount(entry.usableHosts),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Icon(
                                imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (isExpanded) "Collapse binary mask" else "Expand binary mask",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        AnimatedVisibility(visible = isExpanded) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text(
                                    text = "Binary Mask (32-bit):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = entry.binaryMask,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Total Addresses: ${CseNetworkingEngine.formatCompactCount(entry.totalAddresses)}  •  Usable Hosts: ${CseNetworkingEngine.formatCompactCount(entry.usableHosts)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortsDirectorySection(
    query: String,
    onQueryChange: (String) -> Unit,
    selectedProto: PortProtocol,
    onSelectProto: (PortProtocol) -> Unit,
    entries: List<NetworkPortEntry>,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search port, SSH, 443, DNS, database...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ports_search_input")
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PortProtocol.entries.forEach { proto ->
                val tag = when (proto) {
                    PortProtocol.ALL -> "ports_proto_all"
                    PortProtocol.TCP -> "ports_proto_tcp"
                    PortProtocol.UDP -> "ports_proto_udp"
                    PortProtocol.BOTH -> "ports_proto_both"
                }
                FilterChip(
                    selected = selectedProto == proto,
                    onClick = { onSelectProto(proto) },
                    label = { Text(proto.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag(tag)
                )
            }
            Text(
                text = "${entries.size} ports",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 6.dp)
            )
        }

        if (entries.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No ports match \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("ports_directory_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
            ) {
                items(entries, key = { "${it.port}_${it.protocol.name}" }) { entry ->
                    val protoAccent = when (entry.protocol) {
                        PortProtocol.TCP -> MaterialTheme.colorScheme.primary
                        PortProtocol.UDP -> labColors.currentFlow
                        PortProtocol.BOTH -> labColors.logicHigh
                        PortProtocol.ALL -> MaterialTheme.colorScheme.secondary
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("port_card_${entry.port}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = protoAccent.copy(alpha = 0.14f),
                                modifier = Modifier.width(66.dp)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = entry.port.toString(),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = protoAccent
                                    )
                                    Text(
                                        text = entry.protocol.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = protoAccent
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = entry.service,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (entry.isEncrypted) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = "Encrypted protocol",
                                            tint = labColors.logicHigh,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Text(
                                            text = entry.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = entry.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.1f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent
            )
        }
    }
}

@Composable
private fun MonoDetailRow(label: String, value: String) {
    CopyableMonoRow(label = label, value = value)
}
