package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.BooleanLogicEngine
import com.example.domain.calculators.LogicAnalysisResult
import com.example.domain.calculators.LogicCellValue
import com.example.domain.calculators.LogicSimplificationForm
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class LogicLabTab(val label: String, val tag: String) {
    KMAP("K-Map", "logic_tab_kmap"),
    TABLE("Truth Table", "logic_tab_table"),
    EXPRESSION("Expression", "logic_tab_expr")
}

@Composable
fun BooleanKmapLabPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var activeTab by rememberSaveable { mutableStateOf(LogicLabTab.KMAP) }
    var varCount by rememberSaveable { mutableIntStateOf(3) }
    var form by rememberSaveable { mutableStateOf(LogicSimplificationForm.SOP) }
    var expressionText by rememberSaveable { mutableStateOf("A'B + AC") }
    var expressionError by rememberSaveable { mutableStateOf<String?>(null) }

    // Persist truth table cells as compact string of '0'/'1'/'X'
    var cellsState by rememberSaveable {
        val initial = BooleanLogicEngine.evaluateExpression("A'B + AC", 3).values
            ?: List(8) { LogicCellValue.ZERO }
        mutableStateOf(initial.joinToString("") { it.symbol })
    }

    val cells = remember(cellsState, varCount) {
        val needed = 1 shl varCount
        List(needed) { idx ->
            when (cellsState.getOrNull(idx)) {
                '1' -> LogicCellValue.ONE
                'X' -> LogicCellValue.DONT_CARE
                else -> LogicCellValue.ZERO
            }
        }
    }

    val analysis = remember(cells, varCount) {
        BooleanLogicEngine.analyze(cells, varCount)
    }

    val groupPalette = remember(labColors, MaterialTheme.colorScheme.primary) {
        listOf(
            labColors.voltagePositive,
            labColors.logicHigh,
            labColors.currentFlow,
            labColors.warningColor,
            labColors.traceChannels.getOrElse(3) { labColors.logicHigh },
            labColors.traceChannels.getOrElse(1) { labColors.voltagePositive }
        )
    }

    fun updateCells(newList: List<LogicCellValue>) {
        cellsState = newList.joinToString("") { it.symbol }
    }

    fun switchVarCount(nextCount: Int) {
        if (nextCount == varCount) return
        val newSize = 1 shl nextCount
        val old = cells
        val resized = List(newSize) { idx -> old.getOrElse(idx) { LogicCellValue.ZERO } }
        varCount = nextCount
        updateCells(resized)
        expressionError = null
    }

    LaunchedEffect(analysis, form) {
        val rows = mutableListOf(
            "Variables" to analysis.variables.joinToString(", "),
            "Minimal SOP" to "F = ${analysis.sopExpression}",
            "Minimal POS" to "F = ${analysis.posExpression}",
            "SOP Literals" to "${analysis.sopLiteralCount} literals / ${analysis.sopGroups.size} group(s)",
            "POS Literals" to "${analysis.posLiteralCount} literals / ${analysis.posGroups.size} group(s)",
            "Minterms" to analysis.mintermNotation,
            "Maxterms" to analysis.maxtermNotation
        )
        val activeGroups = if (form == LogicSimplificationForm.SOP) analysis.sopGroups else analysis.posGroups
        activeGroups.forEachIndexed { idx, g ->
            rows += "${form.name} Group #${idx + 1}" to "${g.term} covers {${g.coveredMinterms.sorted().joinToString(", ")}}"
        }
        onReportSnapshot(
            rows,
            "F(SOP) = ${analysis.sopExpression}  |  F(POS) = ${analysis.posExpression}"
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("boolean_kmap_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned tab selector above scroll container
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LogicLabTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag(tab.tag)
                )
            }
            VerticalDivider(modifier = Modifier.height(22.dp))
            listOf(2, 3, 4).forEach { n ->
                FilterChip(
                    selected = varCount == n,
                    onClick = { switchVarCount(n) },
                    label = { Text("${n}V", fontFamily = JetBrainsMonoFontFamily, maxLines = 1) },
                    modifier = Modifier.testTag("logic_vars_$n")
                )
            }
        }

        // Quick preset chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BooleanLogicEngine.presets.forEach { preset ->
                AssistChip(
                    onClick = {
                        varCount = preset.varCount
                        expressionText = preset.expression
                        val eval = BooleanLogicEngine.evaluateExpression(
                            preset.expression,
                            preset.varCount,
                            preset.dontCares
                        )
                        if (eval.values != null) {
                            updateCells(eval.values)
                            expressionError = null
                        }
                    },
                    label = { Text("${preset.label} (${preset.varCount}V)", maxLines = 1) },
                    modifier = Modifier.testTag("logic_preset_${preset.id}")
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                LogicLabTab.KMAP -> {
                    // SOP / POS toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LogicSimplificationForm.entries.forEach { f ->
                            FilterChip(
                                selected = form == f,
                                onClick = { form = f },
                                label = { Text(if (f == LogicSimplificationForm.SOP) "SOP (1s)" else "POS (0s)", maxLines = 1) },
                                modifier = Modifier.testTag("logic_form_${f.name.lowercase()}")
                            )
                        }
                    }

                    KmapInteractiveGrid(
                        analysis = analysis,
                        form = form,
                        groupPalette = groupPalette,
                        onCycleCell = { minterm ->
                            val updated = cells.toMutableList()
                            updated[minterm] = updated[minterm].next()
                            updateCells(updated)
                        }
                    )

                    SimplifiedResultCard(
                        analysis = analysis,
                        form = form,
                        groupPalette = groupPalette
                    )
                }

                LogicLabTab.TABLE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { updateCells(List(1 shl varCount) { LogicCellValue.ZERO }) },
                            modifier = Modifier.weight(1f).testTag("tt_all_zero_btn")
                        ) { Text("All 0", maxLines = 1) }
                        OutlinedButton(
                            onClick = { updateCells(List(1 shl varCount) { LogicCellValue.ONE }) },
                            modifier = Modifier.weight(1f).testTag("tt_all_one_btn")
                        ) { Text("All 1", maxLines = 1) }
                        OutlinedButton(
                            onClick = {
                                updateCells(
                                    cells.map {
                                        when (it) {
                                            LogicCellValue.ZERO -> LogicCellValue.ONE
                                            LogicCellValue.ONE -> LogicCellValue.ZERO
                                            LogicCellValue.DONT_CARE -> LogicCellValue.DONT_CARE
                                        }
                                    }
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("tt_invert_btn")
                        ) { Text("Invert", maxLines = 1) }
                    }

                    TruthTableCard(
                        analysis = analysis,
                        onCycleCell = { minterm ->
                            val updated = cells.toMutableList()
                            updated[minterm] = updated[minterm].next()
                            updateCells(updated)
                        }
                    )

                    SimplifiedResultCard(
                        analysis = analysis,
                        form = form,
                        groupPalette = groupPalette
                    )
                }

                LogicLabTab.EXPRESSION -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Boolean Expression Parser",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = expressionText,
                                onValueChange = {
                                    expressionText = it
                                    expressionError = null
                                },
                                label = { Text("F(${analysis.variables.joinToString(",")}) =") },
                                placeholder = { Text("e.g. A'B + AC  or  A ^ B ^ C") },
                                singleLine = true,
                                isError = expressionError != null,
                                supportingText = {
                                    Text(
                                        expressionError ?: "Operators: ' or ! (NOT), · or & or AB (AND), + or | (OR), ^ (XOR)"
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("logic_expr_input")
                            )

                            // Quick token buttons
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                (analysis.variables + listOf("'", "+", "·", "^", "(", ")", "!")).forEach { tok ->
                                    AssistChip(
                                        onClick = {
                                            expressionText += tok
                                            expressionError = null
                                        },
                                        label = { Text(tok, fontFamily = JetBrainsMonoFontFamily) }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = {
                                        val eval = BooleanLogicEngine.evaluateExpression(
                                            expressionText,
                                            varCount
                                        )
                                        if (eval.values != null) {
                                            updateCells(eval.values)
                                            expressionError = null
                                        } else {
                                            expressionError = eval.error
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("logic_apply_expr_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Apply to K-Map & Table", maxLines = 1)
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (expressionError == null) {
                                    Icon(
                                        Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = labColors.logicHigh,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Ready • Tap Apply to simplify & visualize groups",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Icon(
                                        Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        expressionError.orEmpty(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    SimplifiedResultCard(
                        analysis = analysis,
                        form = form,
                        groupPalette = groupPalette
                    )
                }
            }
        }
    }
}

@Composable
private fun KmapInteractiveGrid(
    analysis: LogicAnalysisResult,
    form: LogicSimplificationForm,
    groupPalette: List<androidx.compose.ui.graphics.Color>,
    onCycleCell: (Int) -> Unit
) {
    val labColors = LocalLabColors.current
    val rowCodes = remember(analysis.varCount) { BooleanLogicEngine.rowGrayCodes(analysis.varCount) }
    val colCodes = remember(analysis.varCount) { BooleanLogicEngine.colGrayCodes(analysis.varCount) }
    val rowBits = if (analysis.varCount == 4) 2 else 1
    val colBits = if (analysis.varCount == 2) 1 else 2
    val activeGroups = if (form == LogicSimplificationForm.SOP) analysis.sopGroups else analysis.posGroups

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Karnaugh Map (Gray Code)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tap cell: 0 → 1 → X",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Column headers
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.width(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${BooleanLogicEngine.rowHeaderLabel(analysis.varCount)}\\${BooleanLogicEngine.colHeaderLabel(analysis.varCount)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                colCodes.forEach { cc ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = BooleanLogicEngine.grayBitLabel(cc, colBits),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Rows
            rowCodes.forEach { rc ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.width(52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = BooleanLogicEngine.grayBitLabel(rc, rowBits),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    colCodes.forEach { cc ->
                        val minterm = BooleanLogicEngine.mintermAt(analysis.varCount, rc, cc)
                        val cellVal = analysis.values[minterm]
                        val membership = activeGroups.mapIndexedNotNull { gIdx, g ->
                            if (minterm in g.coveredMinterms) gIdx else null
                        }
                        val firstColor = membership.firstOrNull()?.let { groupPalette[it % groupPalette.size] }
                        val cellBg = when {
                            firstColor != null -> firstColor.copy(alpha = 0.16f)
                            cellVal == LogicCellValue.ONE -> labColors.logicHigh.copy(alpha = 0.10f)
                            cellVal == LogicCellValue.DONT_CARE -> labColors.warningColor.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.surfaceContainer
                        }
                        val cellBorder = when {
                            firstColor != null -> firstColor
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(cellBg)
                                .border(
                                    width = if (firstColor != null) 1.5.dp else 1.dp,
                                    color = cellBorder,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable { onCycleCell(minterm) }
                                .padding(4.dp)
                                .testTag("kmap_cell_$minterm"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = cellVal.symbol,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = when (cellVal) {
                                        LogicCellValue.ONE -> labColors.logicHigh
                                        LogicCellValue.DONT_CARE -> labColors.warningColor
                                        LogicCellValue.ZERO -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "m$minterm",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    membership.take(3).forEach { gIdx ->
                                        Box(
                                            modifier = Modifier
                                                .size(6.dp)
                                                .clip(CircleShape)
                                                .background(groupPalette[gIdx % groupPalette.size])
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
private fun TruthTableCard(
    analysis: LogicAnalysisResult,
    onCycleCell: (Int) -> Unit
) {
    val labColors = LocalLabColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("truth_table_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(34.dp))
                analysis.variables.forEach { v ->
                    Text(v, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
                Text("F", style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.Center, modifier = Modifier.width(64.dp))
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            analysis.values.forEachIndexed { minterm, value ->
                val bits = minterm.toString(2).padStart(analysis.varCount, '0')
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onCycleCell(minterm) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .testTag("tt_row_toggle_$minterm"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "m$minterm",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(34.dp)
                    )
                    bits.forEach { b ->
                        Text(
                            text = b.toString(),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            textAlign = TextAlign.Center,
                            color = if (b == '1') MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when (value) {
                            LogicCellValue.ONE -> labColors.logicHigh.copy(alpha = 0.16f)
                            LogicCellValue.DONT_CARE -> labColors.warningColor.copy(alpha = 0.18f)
                            LogicCellValue.ZERO -> MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        modifier = Modifier.width(56.dp)
                    ) {
                        Text(
                            text = value.symbol,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = when (value) {
                                LogicCellValue.ONE -> labColors.logicHigh
                                LogicCellValue.DONT_CARE -> labColors.warningColor
                                LogicCellValue.ZERO -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    }
                }
                if (minterm < analysis.values.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun SimplifiedResultCard(
    analysis: LogicAnalysisResult,
    form: LogicSimplificationForm,
    groupPalette: List<androidx.compose.ui.graphics.Color>
) {
    val activeGroups = if (form == LogicSimplificationForm.SOP) analysis.sopGroups else analysis.posGroups
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("logic_result_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Simplified Expressions & Canonical Forms",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            CopyableMonoRow(
                label = "Minimal SOP (${analysis.sopLiteralCount} literals, ${analysis.sopGroups.size} group(s))",
                value = "F = ${analysis.sopExpression}",
                copyTestTag = "copy_sop_btn",
                valueColor = MaterialTheme.colorScheme.primary
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CopyableMonoRow(
                label = "Minimal POS (${analysis.posLiteralCount} literals, ${analysis.posGroups.size} group(s))",
                value = "F = ${analysis.posExpression}",
                copyTestTag = "copy_pos_btn"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            CopyableMonoRow(
                label = "Minterms",
                value = analysis.mintermNotation,
                copyTestTag = "copy_minterms_btn"
            )
            CopyableMonoRow(
                label = "Maxterms",
                value = analysis.maxtermNotation,
                copyTestTag = "copy_maxterms_btn"
            )

            if (activeGroups.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "${form.name} Prime Implicant Groups",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                activeGroups.forEachIndexed { idx, grp ->
                    val dotColor = groupPalette[idx % groupPalette.size]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = grp.term,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = dotColor
                        )
                        Text(
                            text = "covers {${grp.coveredMinterms.sorted().joinToString(", ")}}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
