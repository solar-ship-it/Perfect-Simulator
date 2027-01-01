package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.reference.IecNecReferenceTables
import com.example.domain.reference.IecNecReferenceTables.RefTab
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun IecNecReferenceLabPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(RefTab.IP_IK.name) }
    var filterText by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(initialPrefill) {
        val hint = initialPrefill["tab"]
        if (hint != null && RefTab.entries.any { it.name == hint }) tabName = hint
    }
    val activeTab = RefTab.entries.firstOrNull { it.name == tabName } ?: RefTab.IP_IK
    val q = filterText.trim().lowercase()

    LaunchedEffect(activeTab) {
        onReportSnapshot(
            listOf("Reference Table" to activeTab.label, "Standard" to "IEC / NEC Quick Guide"),
            "Field lookup tables: IP/IK, HD 308/NEC colors, 40% conduit fill, MCB/RCD & solar tilt"
        )
    }

    Column(modifier = modifier.fillMaxSize().testTag("iec_ref_lab_pane"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            RefTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("iec_tab_${tab.name.lowercase()}")
                )
            }
        }
        OutlinedTextField(
            value = filterText,
            onValueChange = { filterText = it },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Filter table rows...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("iec_filter_input")
        )

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (activeTab) {
                RefTab.IP_IK -> IpIkTableSection(q)
                RefTab.WIRE_COLORS -> WireColorTableSection(q)
                RefTab.CONDUIT_FILL -> ConduitFillTableSection(q)
                RefTab.BREAKERS_RCD -> BreakersRcdSection(q)
                RefTab.SOLAR_TILT -> SolarTiltSection(q)
            }
        }
    }
}

@Composable
private fun IpIkTableSection(q: String) {
    RefCard("IEC 60529 IP Digits (Solid | Liquid)") {
        IecNecReferenceTables.ipDigits.filter {
            q.isEmpty() || it.digit.lowercase().contains(q) || it.solidDesc.lowercase().contains(q) || it.liquidDesc.lowercase().contains(q)
        }.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(row.digit, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, modifier = Modifier.width(28.dp), color = MaterialTheme.colorScheme.primary)
                Text(row.solidDesc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                Text(row.liquidDesc, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
    }
    RefCard("IEC 62262 IK Impact Ratings") {
        IecNecReferenceTables.ikRatings.filter {
            q.isEmpty() || it.code.lowercase().contains(q) || it.typicalUse.lowercase().contains(q)
        }.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(row.code, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, modifier = Modifier.width(46.dp), color = MaterialTheme.colorScheme.primary)
                Text(row.energyJ, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium, modifier = Modifier.width(56.dp))
                Text(row.typicalUse, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WireColorTableSection(q: String) {
    RefCard("IEC 60446 / HD 308 vs NEC Wire Colors") {
        IecNecReferenceTables.wireColors.filter {
            q.isEmpty() || it.standard.lowercase().contains(q) || it.conductor.lowercase().contains(q) || it.colorName.lowercase().contains(q)
        }.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier.size(18.dp).clip(CircleShape).background(Color(row.hex))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                )
                Column(Modifier.weight(1f)) {
                    Text("${row.conductor} — ${row.colorName}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    Text(row.standard, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = JetBrainsMonoFontFamily)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        }
    }
}

@Composable
private fun ConduitFillTableSection(q: String) {
    RefCard("Max Conductors per Conduit (40% Fill Limit)") {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Text("Size", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f))
            listOf("2.5", "4", "6", "10", "16", "25").forEach { sz ->
                Text(sz, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.weight(0.7f))
            }
        }
        HorizontalDivider()
        IecNecReferenceTables.conduitFills.filter {
            q.isEmpty() || it.tradeSize.lowercase().contains(q) || it.mmDia.lowercase().contains(q)
        }.forEach { r ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${r.tradeSize} (${r.mmDia})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.2f))
                listOf(r.max2p5mm2, r.max4mm2, r.max6mm2, r.max10mm2, r.max16mm2, r.max25mm2).forEach { cnt ->
                    Text(cnt.toString(), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, modifier = Modifier.weight(0.7f))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }
        Text("Conductor cross-sections in mm² (Cu PVC/THHN). NEC Ch. 9: 53% (1 wire), 31% (2 wires), 40% (3+ wires).", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BreakersRcdSection(q: String) {
    RefCard("MCB Trip Curves (IEC 60898-1)") {
        IecNecReferenceTables.breakerCurves.filter {
            q.isEmpty() || it.curve.lowercase().contains(q) || it.typicalLoad.lowercase().contains(q)
        }.forEach { row ->
            Column(Modifier.padding(vertical = 3.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(row.curve, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Text(row.magTrip, fontFamily = JetBrainsMonoFontFamily, style = MaterialTheme.typography.labelMedium)
                }
                Text(row.typicalLoad, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
    RefCard("RCD / RCCB Sensitivity Types (IEC 61008/62423)") {
        IecNecReferenceTables.rcdTypes.filter {
            q.isEmpty() || it.type.lowercase().contains(q) || it.detects.lowercase().contains(q) || it.typicalUse.lowercase().contains(q)
        }.forEach { row ->
            Column(Modifier.padding(vertical = 3.dp)) {
                Text("${row.type} · ${row.detects}", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                Text(row.typicalUse, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
}

@Composable
private fun SolarTiltSection(q: String) {
    RefCard("Optimal Fixed Tilt Angle by Latitude") {
        IecNecReferenceTables.solarTilts.filter {
            q.isEmpty() || it.latitudeBand.lowercase().contains(q) || it.yearRoundDeg.lowercase().contains(q)
        }.forEach { row ->
            Column(Modifier.padding(vertical = 3.dp)) {
                Text(row.latitudeBand, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                Text(
                    "Year: ${row.yearRoundDeg} · Winter: ${row.winterDeg} · Summer: ${row.summerDeg}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
        }
    }
    RefCard("Bifacial Ground Albedo Guide") {
        IecNecReferenceTables.albedoGuide.filter {
            q.isEmpty() || it.first.lowercase().contains(q)
        }.forEach { (surface, albedo) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(surface, style = MaterialTheme.typography.bodySmall)
                Text(albedo, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun RefCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}
