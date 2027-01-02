package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.LocalReportHistoryStore
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ReportToolGroup(val label: String) {
    ALL("All"),
    PDF_BOQ("PDF & BOQ"),
    AUDIT_INSPECTION("Audit & Field"),
    COMPLIANCE_CAD("Compliance & CAD"),
    ANALYSIS("Analysis Reports")
}

private data class ReportToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val outputBadge: String,
    val group: ReportToolGroup,
    val icon: ImageVector
)

@Composable
fun ReportToolsHubPane(
    onOpenLab: (String) -> Unit,
    onOpenDesigner: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lab = LocalLabColors.current

    var query by rememberSaveable { mutableStateOf("") }
    var selectedGroupName by rememberSaveable { mutableStateOf(ReportToolGroup.ALL.name) }

    val selectedGroup = ReportToolGroup.entries.firstOrNull { it.name == selectedGroupName } ?: ReportToolGroup.ALL

    val savedProposals = remember { LocalReportHistoryStore.listProposals(context) }
    val savedAudits = remember { LocalReportHistoryStore.listAudits(context) }
    var showBrandingCard by rememberSaveable { mutableStateOf(false) }
    val brandingProfile = remember(showBrandingCard) { CompanyBrandingStore.load(context) }

    val tools = remember {
        listOf(
            ReportToolItem(
                id = "solar_boq_lab",
                title = "Solar BOQ & Proposal PDF",
                subtitle = "Turnkey bill of quantities, VAT, EPC margin, branding & A4 client proposal PDF",
                outputBadge = "A4 PDF",
                group = ReportToolGroup.PDF_BOQ,
                icon = Icons.Default.PictureAsPdf
            ),
            ReportToolItem(
                id = "solar_boq_tender_lab",
                title = "Tender BOQ & Net-Metering PDF",
                subtitle = "Itemized pricing, contingency, cost/Wp & BPDB / DESCO / BREB approval application PDF",
                outputBadge = "Approval PDF",
                group = ReportToolGroup.PDF_BOQ,
                icon = Icons.Default.RequestQuote
            ),
            ReportToolItem(
                id = "solar_audit_lab",
                title = "Site Audit & Commissioning",
                subtitle = "IEC 62446 PV string Voc/Isc/IR log, earthing, RCD test, QR scanner & branded PDF report",
                outputBadge = "Audit PDF",
                group = ReportToolGroup.AUDIT_INSPECTION,
                icon = Icons.Default.FactCheck
            ),
            ReportToolItem(
                id = "site_inspection_inspector_lab",
                title = "Site Photo Tag & Voice Inspector",
                subtitle = "Offline field evidence photo tagging, voice memo notes & defect severity log",
                outputBadge = "Field Log",
                group = ReportToolGroup.AUDIT_INSPECTION,
                icon = Icons.Default.PhotoCamera
            ),
            ReportToolItem(
                id = "thermal_drone_inspector_lab",
                title = "Thermal Drone Thermography",
                subtitle = "Infrared hotspot anomaly report, delta-T diagnostics & corrective action table",
                outputBadge = "IR Report",
                group = ReportToolGroup.AUDIT_INSPECTION,
                icon = Icons.Default.Thermostat
            ),
            ReportToolItem(
                id = "substation_protection_lab",
                title = "Substation & Protection Relay",
                subtitle = "11kV/400V TX FLA, fault kA, 50/51 & 51N relay sizing, VCB/CT & net-metering checks",
                outputBadge = "Relay Sheet",
                group = ReportToolGroup.COMPLIANCE_CAD,
                icon = Icons.Default.Transform
            ),
            ReportToolItem(
                id = "pcb_gerber_lab",
                title = "PCB Netlist & Gerber Export",
                subtitle = "RS-274X Gerber layers, Excellon drill, KiCad netlist & fabrication output package",
                outputBadge = "CAD / Fab",
                group = ReportToolGroup.COMPLIANCE_CAD,
                icon = Icons.Default.DeveloperBoard
            ),
            ReportToolItem(
                id = "cloud_sync_markup_lab",
                title = "Project Review & Markup Log",
                subtitle = "Engineering markups, blocker tracking, branded PDF Sign-Off, 1-tap copy & email share",
                outputBadge = "Sign-Off PDF",
                group = ReportToolGroup.COMPLIANCE_CAD,
                icon = Icons.Default.FactCheck
            ),
            ReportToolItem(
                id = "solar_roi_lab",
                title = "Solar PV ROI & Payback Report",
                subtitle = "Net metering savings, payback years, CO2 offset & exportable lab PDF report",
                outputBadge = "ROI PDF",
                group = ReportToolGroup.ANALYSIS,
                icon = Icons.Default.WbSunny
            ),
            ReportToolItem(
                id = "load_lab",
                title = "Load & Electricity Bill Report",
                subtitle = "Home/factory connected load schedule, slab tariff breakdown & exportable PDF",
                outputBadge = "Load PDF",
                group = ReportToolGroup.ANALYSIS,
                icon = Icons.Default.Bolt
            ),
            ReportToolItem(
                id = "dc_combiner_spd_lab",
                title = "DC Combiner, SPD & Earth Report",
                subtitle = "String fuse, isolator, voltage drop, SPD rating & Dwight earth pit sizing sheet",
                outputBadge = "Calc PDF",
                group = ReportToolGroup.ANALYSIS,
                icon = Icons.Default.ElectricalServices
            ),
            ReportToolItem(
                id = "bess_dispatch_lab",
                title = "BESS Peak Shaving Report",
                subtitle = "24-hour microgrid dispatch profile, battery SoC & monthly demand savings summary",
                outputBadge = "Sim Report",
                group = ReportToolGroup.ANALYSIS,
                icon = Icons.Default.BatteryChargingFull
            )
        )
    }

    val filtered = remember(tools, query, selectedGroup) {
        val q = query.trim()
        tools.filter { t ->
            (selectedGroup == ReportToolGroup.ALL || t.group == selectedGroup) &&
                (q.isEmpty() || t.title.contains(q, true) || t.subtitle.contains(q, true) || t.outputBadge.contains(q, true))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
            .testTag("report_tools_hub_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary Hero Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.Assessment, contentDescription = null, tint = cs.primary, modifier = Modifier.size(26.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Report Tools Center", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "All PDF proposals, BOQ sheets, site audits, inspections, CAD exports & analysis reports in one place.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportSummaryPill("Tools", "${tools.size}", Modifier.weight(1f).fillMaxHeight())
                    ReportSummaryPill("Saved BOQs", "${savedProposals.size}", Modifier.weight(1f).fillMaxHeight())
                    ReportSummaryPill("Saved Audits", "${savedAudits.size}", Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        // Shared Company Branding Toggle Card (applies to BOQ, Audit, Net-Metering, Thermal & SLD PDFs)
        Surface(
            onClick = { showBrandingCard = !showBrandingCard },
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, if (showBrandingCard) cs.primary.copy(alpha = 0.55f) else cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("report_branding_toggle_btn")
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Business, contentDescription = null, tint = cs.primary)
                Column(Modifier.weight(1f)) {
                    Text(
                        "Shared Report Branding",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        if (brandingProfile.companyName.isNotBlank()) {
                            "${brandingProfile.companyName} · Shared across all PDF exporters"
                        } else {
                            "Tap to configure logo & company details for all PDF reports"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    if (showBrandingCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (showBrandingCard) "Collapse branding" else "Expand branding"
                )
            }
        }
        if (showBrandingCard) {
            CompanyBrandingCard(modifier = Modifier.testTag("report_branding_card_embedded"))
        }

        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search PDF, BOQ, audit, thermal, Gerber...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().testTag("report_tools_search_input")
        )

        // Category Filter Chips
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ReportToolGroup.entries.forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { selectedGroupName = group.name },
                    label = { Text(group.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("report_group_${group.name.lowercase()}")
                )
            }
        }

        // Tool List
        Text(
            "${filtered.size} report tool${if (filtered.size == 1) "" else "s"}",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )

        if (filtered.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "No report tools match \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            filtered.forEach { tool ->
                val accent = when (tool.group) {
                    ReportToolGroup.PDF_BOQ -> lab.warningColor
                    ReportToolGroup.AUDIT_INSPECTION -> lab.logicHigh
                    ReportToolGroup.COMPLIANCE_CAD -> lab.voltagePositive
                    ReportToolGroup.ANALYSIS -> cs.primary
                    ReportToolGroup.ALL -> cs.primary
                }
                ReportToolRowCard(
                    tool = tool,
                    accent = accent,
                    onClick = { onOpenLab(tool.id) }
                )
            }
        }

        // Saved Report History Preview
        if (savedProposals.isNotEmpty() || savedAudits.isNotEmpty()) {
            HorizontalDivider()
            Text("Saved Local Report History", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.US) }

            savedProposals.take(3).forEach { rec ->
                SavedHistoryRow(
                    title = rec.clientName.ifBlank { "Solar BOQ Proposal" },
                    subtitle = "BOQ · ${String.format(Locale.US, "%.1f", rec.systemKw)} kWp · ${dateFmt.format(Date(rec.createdAtMs))}",
                    badge = rec.currencyCode,
                    onClick = { onOpenLab("solar_boq_lab") }
                )
            }
            savedAudits.take(3).forEach { rec ->
                SavedHistoryRow(
                    title = rec.clientName.ifBlank { "Site Audit Report" },
                    subtitle = "Audit · ${rec.utilityName} · ${dateFmt.format(Date(rec.createdAtMs))}",
                    badge = "Audit",
                    onClick = { onOpenLab("solar_audit_lab") }
                )
            }
        }

        // Active Circuit Schematic Export Shortcut
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(12.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Description, contentDescription = null, tint = cs.primary)
                Column(Modifier.weight(1f)) {
                    Text("Schematic PDF, BOM & CSV", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Export your active circuit schematic, SLD PDF, BOM, or waveform CSV from Studio.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = onOpenDesigner,
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("report_open_studio_btn")
                ) {
                    Text("Studio")
                }
            }
        }
    }
}

@Composable
private fun ReportSummaryPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(
            Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                value,
                style = MaterialTheme.typography.titleMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReportToolRowCard(
    tool: ReportToolItem,
    accent: Color,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = cs.surfaceContainerLow,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .testTag("report_tool_card_${tool.id}")
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.14f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(tool.icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    tool.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tool.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.4f)),
                modifier = Modifier.widthIn(max = 104.dp)
            ) {
                Text(
                    tool.outputBadge,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedHistoryRow(
    title: String,
    subtitle: String,
    badge: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(8.dp))
            Text(badge, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.primary, fontWeight = FontWeight.Bold)
        }
    }
}
