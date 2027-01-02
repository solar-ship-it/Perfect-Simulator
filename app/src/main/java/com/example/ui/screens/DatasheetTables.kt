package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.reference.BrandComplianceRow
import com.example.domain.reference.SolarInverterDatasheet
import com.example.domain.reference.SolarPanelDatasheet
import com.example.domain.reference.SredaOfficialRecord
import com.example.domain.reference.SredaStatus
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

enum class PanelSortColumn(val label: String) {
    DEFAULT("Default"),
    BRAND("Brand"),
    MODEL("Model"),
    PMAX("Pmax (W)"),
    VOC("Voc (V)"),
    VMP("Vmp (V)"),
    ISC("Isc (A)"),
    IMP("Imp (A)"),
    EFF("Eff (%)"),
    WEIGHT("Wt (kg)")
}

enum class InverterSortColumn(val label: String) {
    DEFAULT("Default"),
    BRAND("Brand"),
    MODEL("Model"),
    AC_KW("AC (kW)"),
    MAX_PV("Max PV"),
    MAX_DC("Max DC"),
    STARTUP("Start (V)"),
    MPPTS("MPPTs"),
    IMAX("Imax (A)"),
    EFF("Eff (%)")
}

private fun tblFmt(v: Double, digits: Int): String = String.format(Locale.US, "%.${digits}f", v)

@Composable
fun PanelDatasheetTable(
    panels: List<SolarPanelDatasheet>,
    onOpenDetail: (SolarPanelDatasheet) -> Unit,
    onSelectForMatch: (SolarPanelDatasheet) -> Unit,
    sortColumn: PanelSortColumn = PanelSortColumn.DEFAULT,
    sortAscending: Boolean = true,
    onSortColumn: (PanelSortColumn) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val hScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Tap column headers to sort · Scroll sideways for all columns · Tap any row for specs",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("sd_panels_table")
        ) {
            Column(Modifier.horizontalScroll(hScroll)) {
                // Header row
                Row(
                    modifier = Modifier
                        .background(cs.surfaceContainerHighest)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TblHeaderCell("#", 42.dp, TextAlign.Center)
                    TblDivider()
                    TblSortHeaderCell("Brand", 112.dp, sortColumn == PanelSortColumn.BRAND, sortAscending, TextAlign.Start, "sd_sort_panel_brand") { onSortColumn(PanelSortColumn.BRAND) }
                    TblDivider()
                    TblSortHeaderCell("Model", 168.dp, sortColumn == PanelSortColumn.MODEL, sortAscending, TextAlign.Start, "sd_sort_panel_model") { onSortColumn(PanelSortColumn.MODEL) }
                    TblDivider()
                    TblSortHeaderCell("Pmax (W)", 88.dp, sortColumn == PanelSortColumn.PMAX, sortAscending, TextAlign.End, "sd_sort_panel_pmax") { onSortColumn(PanelSortColumn.PMAX) }
                    TblDivider()
                    TblSortHeaderCell("Voc (V)", 80.dp, sortColumn == PanelSortColumn.VOC, sortAscending, TextAlign.End, "sd_sort_panel_voc") { onSortColumn(PanelSortColumn.VOC) }
                    TblDivider()
                    TblSortHeaderCell("Vmp (V)", 80.dp, sortColumn == PanelSortColumn.VMP, sortAscending, TextAlign.End, "sd_sort_panel_vmp") { onSortColumn(PanelSortColumn.VMP) }
                    TblDivider()
                    TblSortHeaderCell("Isc (A)", 76.dp, sortColumn == PanelSortColumn.ISC, sortAscending, TextAlign.End, "sd_sort_panel_isc") { onSortColumn(PanelSortColumn.ISC) }
                    TblDivider()
                    TblSortHeaderCell("Imp (A)", 76.dp, sortColumn == PanelSortColumn.IMP, sortAscending, TextAlign.End, "sd_sort_panel_imp") { onSortColumn(PanelSortColumn.IMP) }
                    TblDivider()
                    TblSortHeaderCell("Eff (%)", 78.dp, sortColumn == PanelSortColumn.EFF, sortAscending, TextAlign.End, "sd_sort_panel_eff") { onSortColumn(PanelSortColumn.EFF) }
                    TblDivider()
                    TblHeaderCell("Cells", 58.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Dimensions (mm)", 142.dp, TextAlign.Center)
                    TblDivider()
                    TblSortHeaderCell("Wt (kg)", 74.dp, sortColumn == PanelSortColumn.WEIGHT, sortAscending, TextAlign.End, "sd_sort_panel_weight") { onSortColumn(PanelSortColumn.WEIGHT) }
                    TblDivider()
                    TblHeaderCell("Type", 92.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Status", 104.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Action", 82.dp, TextAlign.Center)
                }
                HorizontalDivider(color = cs.outlineVariant)

                panels.forEachIndexed { idx, p ->
                    val rowBg = if (idx % 2 == 0) cs.surface else cs.surfaceContainerLow
                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .clickable { onOpenDetail(p) }
                            .heightIn(min = 48.dp)
                            .testTag("sd_panel_card_${p.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TblCell("${idx + 1}", 42.dp, TextAlign.Center, mono = true, color = cs.onSurfaceVariant)
                        TblDivider()
                        TblCell(p.brand, 112.dp, bold = true)
                        TblDivider()
                        TblCell(p.model, 168.dp, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.pmaxW, 0), 88.dp, TextAlign.End, mono = true, bold = true, color = cs.primary)
                        TblDivider()
                        TblCell(tblFmt(p.vocV, 2), 80.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.vmpV, 2), 80.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.iscA, 2), 76.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.impA, 2), 76.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.efficiencyPct, 2), 78.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell("${p.cellCount}", 58.dp, TextAlign.Center, mono = true)
                        TblDivider()
                        TblCell(p.dimensionsMm, 142.dp, TextAlign.Center, mono = true)
                        TblDivider()
                        TblCell(tblFmt(p.weightKg, 1), 74.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(if (p.bifacial) "Bifacial" else "Mono", 92.dp, TextAlign.Center)
                        TblDivider()
                        Box(Modifier.width(104.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            SredaTableBadge(p.sredaStatus)
                        }
                        TblDivider()
                        Box(Modifier.width(82.dp), contentAlignment = Alignment.Center) {
                            TextButton(
                                onClick = { onSelectForMatch(p) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Match", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    if (idx < panels.lastIndex) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
fun InverterDatasheetTable(
    inverters: List<SolarInverterDatasheet>,
    onOpenDetail: (SolarInverterDatasheet) -> Unit,
    onSelectForMatch: (SolarInverterDatasheet) -> Unit,
    sortColumn: InverterSortColumn = InverterSortColumn.DEFAULT,
    sortAscending: Boolean = true,
    onSortColumn: (InverterSortColumn) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val hScroll = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            "Tap column headers to sort · Scroll sideways for all columns · Tap any row for specs",
            style = MaterialTheme.typography.labelSmall,
            color = cs.onSurfaceVariant
        )
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("sd_inverters_table")
        ) {
            Column(Modifier.horizontalScroll(hScroll)) {
                Row(
                    modifier = Modifier
                        .background(cs.surfaceContainerHighest)
                        .heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TblHeaderCell("#", 42.dp, TextAlign.Center)
                    TblDivider()
                    TblSortHeaderCell("Brand", 108.dp, sortColumn == InverterSortColumn.BRAND, sortAscending, TextAlign.Start, "sd_sort_inv_brand") { onSortColumn(InverterSortColumn.BRAND) }
                    TblDivider()
                    TblSortHeaderCell("Model", 174.dp, sortColumn == InverterSortColumn.MODEL, sortAscending, TextAlign.Start, "sd_sort_inv_model") { onSortColumn(InverterSortColumn.MODEL) }
                    TblDivider()
                    TblHeaderCell("Kind", 78.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Φ", 44.dp, TextAlign.Center)
                    TblDivider()
                    TblSortHeaderCell("AC (kW)", 84.dp, sortColumn == InverterSortColumn.AC_KW, sortAscending, TextAlign.End, "sd_sort_inv_ac_kw") { onSortColumn(InverterSortColumn.AC_KW) }
                    TblDivider()
                    TblSortHeaderCell("Max PV", 82.dp, sortColumn == InverterSortColumn.MAX_PV, sortAscending, TextAlign.End, "sd_sort_inv_max_pv") { onSortColumn(InverterSortColumn.MAX_PV) }
                    TblDivider()
                    TblHeaderCell("MPPT (V)", 108.dp, TextAlign.Center)
                    TblDivider()
                    TblSortHeaderCell("Max DC", 80.dp, sortColumn == InverterSortColumn.MAX_DC, sortAscending, TextAlign.End, "sd_sort_inv_max_dc") { onSortColumn(InverterSortColumn.MAX_DC) }
                    TblDivider()
                    TblSortHeaderCell("Start (V)", 80.dp, sortColumn == InverterSortColumn.STARTUP, sortAscending, TextAlign.End, "sd_sort_inv_startup") { onSortColumn(InverterSortColumn.STARTUP) }
                    TblDivider()
                    TblSortHeaderCell("MPPTs", 74.dp, sortColumn == InverterSortColumn.MPPTS, sortAscending, TextAlign.Center, "sd_sort_inv_mppts") { onSortColumn(InverterSortColumn.MPPTS) }
                    TblDivider()
                    TblSortHeaderCell("Imax (A)", 80.dp, sortColumn == InverterSortColumn.IMAX, sortAscending, TextAlign.End, "sd_sort_inv_imax") { onSortColumn(InverterSortColumn.IMAX) }
                    TblDivider()
                    TblSortHeaderCell("Eff (%)", 76.dp, sortColumn == InverterSortColumn.EFF, sortAscending, TextAlign.End, "sd_sort_inv_eff") { onSortColumn(InverterSortColumn.EFF) }
                    TblDivider()
                    TblHeaderCell("IP", 58.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Status", 104.dp, TextAlign.Center)
                    TblDivider()
                    TblHeaderCell("Action", 82.dp, TextAlign.Center)
                }
                HorizontalDivider(color = cs.outlineVariant)

                inverters.forEachIndexed { idx, inv ->
                    val rowBg = if (idx % 2 == 0) cs.surface else cs.surfaceContainerLow
                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .clickable { onOpenDetail(inv) }
                            .heightIn(min = 48.dp)
                            .testTag("sd_inv_card_${inv.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TblCell("${idx + 1}", 42.dp, TextAlign.Center, mono = true, color = cs.onSurfaceVariant)
                        TblDivider()
                        TblCell(inv.brand, 108.dp, bold = true)
                        TblDivider()
                        TblCell(inv.model, 174.dp, mono = true)
                        TblDivider()
                        TblCell(inv.kind.label, 78.dp, TextAlign.Center)
                        TblDivider()
                        TblCell(inv.phaseLabel, 44.dp, TextAlign.Center, bold = true)
                        TblDivider()
                        TblCell(tblFmt(inv.ratedAcKw, 1), 84.dp, TextAlign.End, mono = true, bold = true, color = cs.primary)
                        TblDivider()
                        TblCell(tblFmt(inv.maxPvKw, 1), 82.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell("${tblFmt(inv.mpptMinV, 0)}–${tblFmt(inv.mpptMaxV, 0)}", 108.dp, TextAlign.Center, mono = true)
                        TblDivider()
                        TblCell("${tblFmt(inv.maxDcInputV, 0)}V", 80.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell("${tblFmt(inv.startupV, 0)}V", 80.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell("${inv.mpptCount}×${inv.stringsPerMppt}", 74.dp, TextAlign.Center, mono = true)
                        TblDivider()
                        TblCell(tblFmt(inv.maxInputCurrentPerMpptA, 1), 80.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(tblFmt(inv.maxEfficiencyPct, 1), 76.dp, TextAlign.End, mono = true)
                        TblDivider()
                        TblCell(inv.ipRating, 58.dp, TextAlign.Center, mono = true)
                        TblDivider()
                        Box(Modifier.width(104.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                            SredaTableBadge(inv.sredaStatus)
                        }
                        TblDivider()
                        Box(Modifier.width(82.dp), contentAlignment = Alignment.Center) {
                            TextButton(
                                onClick = { onSelectForMatch(inv) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Match", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        }
                    }
                    if (idx < inverters.lastIndex) {
                        HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
fun BrandComplianceTable(
    rows: List<BrandComplianceRow>,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val hScroll = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("sd_brand_compliance_table")
    ) {
        Column(Modifier.horizontalScroll(hScroll)) {
            Row(
                modifier = Modifier
                    .background(cs.surfaceContainerHighest)
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TblHeaderCell("Brand", 122.dp)
                TblDivider()
                TblHeaderCell("Category", 76.dp, TextAlign.Center)
                TblDivider()
                TblHeaderCell("Models", 62.dp, TextAlign.Center)
                TblDivider()
                TblHeaderCell("Status", 104.dp, TextAlign.Center)
                TblDivider()
                TblHeaderCell("Notes", 240.dp)
            }
            HorizontalDivider(color = cs.outlineVariant)

            rows.forEachIndexed { idx, row ->
                val rowBg = if (idx % 2 == 0) cs.surface else cs.surfaceContainerLow
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .heightIn(min = 44.dp)
                        .testTag("sd_sreda_row_${row.brand.lowercase().replace(' ', '_')}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TblCell(row.brand, 122.dp, bold = true)
                    TblDivider()
                    TblCell(row.category, 76.dp, TextAlign.Center)
                    TblDivider()
                    TblCell("${row.modelCount}", 62.dp, TextAlign.Center, mono = true, bold = true)
                    TblDivider()
                    Box(Modifier.width(104.dp).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                        SredaTableBadge(row.sredaStatus)
                    }
                    TblDivider()
                    TblCell(row.note, 240.dp, color = cs.onSurfaceVariant, maxLines = 2)
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
fun OfficialRegistryTable(
    records: List<SredaOfficialRecord>,
    onCopy: (SredaOfficialRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val hScroll = rememberScrollState()

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth().testTag("sreda_official_table")
    ) {
        Column(Modifier.horizontalScroll(hScroll)) {
            Row(
                modifier = Modifier
                    .background(cs.surfaceContainerHighest)
                    .heightIn(min = 40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TblHeaderCell("SL", 48.dp, TextAlign.Center)
                TblDivider()
                TblHeaderCell("List", 86.dp, TextAlign.Center)
                TblDivider()
                TblHeaderCell("Brand", 118.dp)
                TblDivider()
                TblHeaderCell("Model Number", 180.dp)
                TblDivider()
                TblHeaderCell("Capacity", 86.dp, TextAlign.End)
                TblDivider()
                TblHeaderCell("Fulfilled Standards", 190.dp)
                TblDivider()
                TblHeaderCell("Lab & Ref#", 190.dp)
                TblDivider()
                TblHeaderCell("Copy", 56.dp, TextAlign.Center)
            }
            HorizontalDivider(color = cs.outlineVariant)

            records.forEachIndexed { idx, rec ->
                val rowBg = if (idx % 2 == 0) cs.surface else cs.surfaceContainerLow
                Row(
                    modifier = Modifier
                        .background(rowBg)
                        .heightIn(min = 48.dp)
                        .testTag("sreda_record_${rec.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TblCell(rec.sl, 48.dp, TextAlign.Center, mono = true, color = cs.onSurfaceVariant)
                    TblDivider()
                    TblCell(rec.category.shortLabel, 86.dp, TextAlign.Center)
                    TblDivider()
                    TblCell(rec.brand, 118.dp, bold = true)
                    TblDivider()
                    TblCell(rec.model, 180.dp, mono = true)
                    TblDivider()
                    TblCell(rec.capacity, 86.dp, TextAlign.End, mono = true, bold = true, color = cs.primary)
                    TblDivider()
                    TblCell(rec.standards, 190.dp, color = cs.onSurfaceVariant, maxLines = 2)
                    TblDivider()
                    TblCell(rec.labReference, 190.dp, color = cs.onSurfaceVariant, maxLines = 2)
                    TblDivider()
                    Box(Modifier.width(56.dp), contentAlignment = Alignment.Center) {
                        IconButton(onClick = { onCopy(rec) }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy ${rec.model}", modifier = Modifier.size(18.dp))
                        }
                    }
                }
                if (idx < records.lastIndex) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.55f))
                }
            }
        }
    }
}

@Composable
fun SpecKeyValueTable(
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cs.surfaceContainerHighest)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Parameter", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.45f))
                Text("Specification", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.weight(0.55f))
            }
            HorizontalDivider(color = cs.outlineVariant)
            rows.forEachIndexed { idx, (label, value) ->
                val bg = if (idx % 2 == 0) cs.surface else cs.surfaceContainerLow
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(0.45f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        value,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.55f)
                    )
                }
                if (idx < rows.lastIndex) {
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun TblHeaderCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = align,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    )
}

@Composable
private fun TblSortHeaderCell(
    text: String,
    width: Dp,
    active: Boolean,
    ascending: Boolean,
    align: TextAlign,
    testTag: String,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val arrow = if (active) (if (ascending) " ▲" else " ▼") else ""
    Box(
        modifier = Modifier
            .width(width)
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag(testTag),
        contentAlignment = when (align) {
            TextAlign.End -> Alignment.CenterEnd
            TextAlign.Center -> Alignment.Center
            else -> Alignment.CenterStart
        }
    ) {
        Text(
            text = "$text$arrow",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (active) cs.primary else cs.onSurface,
            textAlign = align,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TblCell(
    text: String,
    width: Dp,
    align: TextAlign = TextAlign.Start,
    mono: Boolean = false,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = 2
) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontFamily = if (mono) JetBrainsMonoFontFamily else null,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
        color = color,
        textAlign = align,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 8.dp, vertical = 6.dp)
    )
}

@Composable
private fun TblDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(28.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    )
}

@Composable
private fun SredaTableBadge(status: SredaStatus) {
    val lab = LocalLabColors.current
    val tint = when (status) {
        SredaStatus.LISTED_BRAND -> lab.logicHigh
        SredaStatus.VERIFY_MODEL -> lab.warningColor
        SredaStatus.NOT_LISTED -> MaterialTheme.colorScheme.outline
    }
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = tint.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.45f))
    ) {
        Text(
            text = status.badge,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = tint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
        )
    }
}
