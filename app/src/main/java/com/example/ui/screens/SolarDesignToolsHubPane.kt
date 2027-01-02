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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class SolarToolGroup(val label: String) {
    ALL("All"),
    LAYOUT_SHADE("Layout & Shade"),
    SIZING_ELECTRICAL("Sizing & Strings"),
    BESS_STORAGE("BESS & Battery"),
    BOQ_AUDIT("BOQ, ROI & Audit")
}

private data class SolarToolItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val badge: String,
    val group: SolarToolGroup,
    val icon: ImageVector
)

@Composable
fun SolarDesignToolsHubPane(
    onOpenTool: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val lab = LocalLabColors.current

    var query by rememberSaveable { mutableStateOf("") }
    var selectedGroupName by rememberSaveable { mutableStateOf(SolarToolGroup.ALL.name) }
    val selectedGroup = SolarToolGroup.entries.firstOrNull { it.name == selectedGroupName } ?: SolarToolGroup.ALL

    val tools = remember {
        listOf(
            // Layout, Shade & Site Design
            SolarToolItem(
                id = "rcc_solar_layout_lab",
                title = "RCC Roof Layout & Shade",
                subtitle = "2D blueprint canvas, parapet & tank shadows, slab load check, ballast & BOM",
                badge = "RCC Layout",
                group = SolarToolGroup.LAYOUT_SHADE,
                icon = Icons.Default.GridOn
            ),
            SolarToolItem(
                id = "solar_3d_rooftop_lab",
                title = "3D Rooftop Solar Heatmap",
                subtitle = "Interactive 3D/2D rooftop canvas, orbit drag, sun-hour shading & row loss table",
                badge = "3D / 2D",
                group = SolarToolGroup.LAYOUT_SHADE,
                icon = Icons.Default.ViewInAr
            ),
            SolarToolItem(
                id = "bd_solar_shadow_lab",
                title = "BD Solar Shadow & Weather",
                subtitle = "10-city sun-path diagram, solar calendar & live Open-Meteo GHI irradiance",
                badge = "Sun Path",
                group = SolarToolGroup.LAYOUT_SHADE,
                icon = Icons.Default.WbSunny
            ),
            SolarToolItem(
                id = "site_inspection_inspector_lab",
                title = "Site Photo Tag & Voice Inspector",
                subtitle = "Offline rooftop survey photo tagging, voice memos & defect severity log",
                badge = "Site Survey",
                group = SolarToolGroup.LAYOUT_SHADE,
                icon = Icons.Default.PhotoCamera
            ),

            // Sizing, Strings & Electrical
            SolarToolItem(
                id = "mppt_lab",
                title = "MPPT & Solar Tracking",
                subtitle = "String Voc/Vmp window, I-V/P-V shading curves, P&O/IncCond & DC/AC clipping",
                badge = "MPPT Lab",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.SolarPower
            ),
            SolarToolItem(
                id = "dc_combiner_spd_lab",
                title = "DC Combiner, SPD & Earth",
                subtitle = "gPV string fuses, DC isolator, cable V-drop, Type I+II SPD & Dwight earth pits",
                badge = "DC Protection",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.ElectricalServices
            ),
            SolarToolItem(
                id = "solar_datasheet_lab",
                title = "PV & Inverter Datasheets",
                subtitle = "SREDA-enlisted panels & 1Φ/3Φ inverters with sortable tables & string matcher",
                badge = "Catalog",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.Verified
            ),
            SolarToolItem(
                id = "solar_pump_lab",
                title = "Solar Pump & VFD MPPT",
                subtitle = "TDH, Hazen-Williams pipe friction, PV array/VFD sizing & affinity curves",
                badge = "Pump / VFD",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.WaterDrop
            ),
            SolarToolItem(
                id = "solar_pv_sizing",
                title = "Solar PV Array Sizing",
                subtitle = "Fast kWp and module count sizing from daily load, PSH & system loss factor",
                badge = "Quick Calc",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.Calculate
            ),
            SolarToolItem(
                id = "mppt_sizing",
                title = "MPPT String Quick Calc",
                subtitle = "Fast series/parallel string voltage & current check calculator",
                badge = "Quick Calc",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.ElectricBolt
            ),
            SolarToolItem(
                id = "inverter_sizing",
                title = "Inverter Sizing Quick Calc",
                subtitle = "Fast AC/DC ratio, continuous load & surge inverter sizing formula",
                badge = "Quick Calc",
                group = SolarToolGroup.SIZING_ELECTRICAL,
                icon = Icons.Default.Power
            ),

            // BESS & Battery Storage
            SolarToolItem(
                id = "bess_lab",
                title = "BESS Sizing & PCS",
                subtitle = "Container, cabinet, transformer & solar-coupled energy storage sizing",
                badge = "BESS Lab",
                group = SolarToolGroup.BESS_STORAGE,
                icon = Icons.Default.BatteryChargingFull
            ),
            SolarToolItem(
                id = "bess_dispatch_lab",
                title = "Dynamic BESS Peak Shaving",
                subtitle = "24-hour microgrid load dispatch, SoC simulation & demand charge savings",
                badge = "Dispatch",
                group = SolarToolGroup.BESS_STORAGE,
                icon = Icons.Default.Timeline
            ),
            SolarToolItem(
                id = "battery_bess_catalog_lab",
                title = "Battery & BESS Catalog",
                subtitle = "Pylontech, Dyness, Huawei LUNA, Deye, BYD, CATL & tubular bank runtime",
                badge = "Catalog",
                group = SolarToolGroup.BESS_STORAGE,
                icon = Icons.Default.Inventory2
            ),
            SolarToolItem(
                id = "battery_capacity",
                title = "Battery Capacity Sizing",
                subtitle = "Quick Ah / kWh bank sizing from load, autonomy days & DoD",
                badge = "Quick Calc",
                group = SolarToolGroup.BESS_STORAGE,
                icon = Icons.Default.BatteryStd
            ),
            SolarToolItem(
                id = "battery_backup",
                title = "Battery Backup Runtime",
                subtitle = "Quick backup runtime estimator for inverter & DC loads",
                badge = "Quick Calc",
                group = SolarToolGroup.BESS_STORAGE,
                icon = Icons.Default.Schedule
            ),

            // BOQ, Financial & Commissioning Audit
            SolarToolItem(
                id = "solar_roi_lab",
                title = "Solar PV ROI & Payback",
                subtitle = "Net-metering bill savings, payback period, cashflow table & CO2 offset",
                badge = "ROI / PDF",
                group = SolarToolGroup.BOQ_AUDIT,
                icon = Icons.Default.TrendingUp
            ),
            SolarToolItem(
                id = "solar_boq_lab",
                title = "Solar BOQ & Proposal PDF",
                subtitle = "Turnkey bill of quantities, VAT, EPC margin & branded A4 client proposal PDF",
                badge = "A4 PDF",
                group = SolarToolGroup.BOQ_AUDIT,
                icon = Icons.Default.PictureAsPdf
            ),
            SolarToolItem(
                id = "solar_boq_tender_lab",
                title = "Tender BOQ & Net-Metering PDF",
                subtitle = "Itemized pricing, contingency & BPDB/DESCO/BREB approval application PDF",
                badge = "Approval PDF",
                group = SolarToolGroup.BOQ_AUDIT,
                icon = Icons.Default.RequestQuote
            ),
            SolarToolItem(
                id = "solar_audit_lab",
                title = "Site Audit & Commissioning",
                subtitle = "IEC 62446 PV string Voc/Isc/IR test log, earthing, RCD & branded PDF",
                badge = "Audit PDF",
                group = SolarToolGroup.BOQ_AUDIT,
                icon = Icons.Default.FactCheck
            ),
            SolarToolItem(
                id = "thermal_drone_inspector_lab",
                title = "Thermal Drone Thermography",
                subtitle = "IR hotspot anomaly editor, IEC TS 62446-3 Delta-T rules & branded PDF export",
                badge = "IR PDF",
                group = SolarToolGroup.BOQ_AUDIT,
                icon = Icons.Default.Thermostat
            )
        )
    }

    val filtered = remember(tools, query, selectedGroup) {
        val q = query.trim()
        tools.filter { t ->
            (selectedGroup == SolarToolGroup.ALL || t.group == selectedGroup) &&
                (q.isEmpty() || t.title.contains(q, true) || t.subtitle.contains(q, true) || t.badge.contains(q, true))
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
            .testTag("solar_design_tools_hub_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = lab.warningColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Default.SolarPower,
                        contentDescription = null,
                        tint = lab.warningColor,
                        modifier = Modifier.size(28.dp)
                    )
                    Column(Modifier.weight(1f)) {
                        Text("Solar Design Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Every rooftop layout, shade, string sizing, datasheet, BESS, BOQ & commissioning tool in one hub.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SolarHubPill("Total Tools", "${tools.size}", Modifier.weight(1f).fillMaxHeight())
                    SolarHubPill("Layout/Shade", "${tools.count { it.group == SolarToolGroup.LAYOUT_SHADE }}", Modifier.weight(1f).fillMaxHeight())
                    SolarHubPill("Sizing/BESS", "${tools.count { it.group == SolarToolGroup.SIZING_ELECTRICAL || it.group == SolarToolGroup.BESS_STORAGE }}", Modifier.weight(1f).fillMaxHeight())
                }
            }
        }

        // Featured Datasheet Directory quick-launch (merged from Home)
        Surface(
            onClick = { onOpenTool("solar_datasheet_lab") },
            shape = RoundedCornerShape(14.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("solar_quick_datasheets_btn")
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 10.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = cs.primary)
                Column(Modifier.weight(1f)) {
                    Text("Datasheet Directory (SREDA)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("Sortable PV panel & 1Φ/3Φ inverter tables, W/kW filters & string matcher", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = cs.primary)
            }
        }

        // Search
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search RCC, shade, MPPT, BOQ, thermal, BESS...") },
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
            modifier = Modifier.fillMaxWidth().testTag("solar_tools_search_input")
        )

        // Category Filter Chips
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SolarToolGroup.entries.forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { selectedGroupName = group.name },
                    label = { Text(group.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("solar_group_${group.name.lowercase()}")
                )
            }
        }

        Text(
            "${filtered.size} solar tool${if (filtered.size == 1) "" else "s"}",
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
                    "No solar tools match \"$query\".",
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp)
                )
            }
        } else {
            filtered.forEach { tool ->
                val accent = when (tool.group) {
                    SolarToolGroup.LAYOUT_SHADE -> lab.warningColor
                    SolarToolGroup.SIZING_ELECTRICAL -> cs.primary
                    SolarToolGroup.BESS_STORAGE -> lab.voltagePositive
                    SolarToolGroup.BOQ_AUDIT -> lab.logicHigh
                    SolarToolGroup.ALL -> lab.warningColor
                }
                SolarToolRowCard(
                    tool = tool,
                    accent = accent,
                    onClick = { onOpenTool(tool.id) }
                )
            }
        }
    }
}

@Composable
private fun SolarHubPill(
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
private fun SolarToolRowCard(
    tool: SolarToolItem,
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
            .testTag("solar_tool_card_${tool.id}")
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
                    tool.badge,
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
