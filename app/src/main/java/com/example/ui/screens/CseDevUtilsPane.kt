package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.DevUtilsEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private enum class DevUtilsTab(val label: String, val tag: String) {
    REGEX("Regex", "dev_tab_regex"),
    JSON("JSON", "dev_tab_json"),
    CRON("Cron", "dev_tab_cron")
}

@Composable
fun CseDevUtilsPane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var activeTab by rememberSaveable { mutableStateOf(DevUtilsTab.REGEX) }

    // Regex state
    var regexPattern by rememberSaveable { mutableStateOf(DevUtilsEngine.regexPresets.first().pattern) }
    var regexText by rememberSaveable { mutableStateOf(DevUtilsEngine.regexPresets.first().sampleText) }
    var regexIgnoreCase by rememberSaveable { mutableStateOf(false) }
    var regexMultiline by rememberSaveable { mutableStateOf(false) }
    var regexDotAll by rememberSaveable { mutableStateOf(false) }

    // JSON state
    var jsonRaw by rememberSaveable { mutableStateOf(DevUtilsEngine.jsonPresets.first().raw) }
    var jsonIndent by rememberSaveable { mutableIntStateOf(2) }
    var jsonMinify by rememberSaveable { mutableStateOf(false) }

    // Cron state
    var cronExpr by rememberSaveable { mutableStateOf(DevUtilsEngine.cronPresets[3].expression) }

    val regexResult = remember(regexPattern, regexText, regexIgnoreCase, regexMultiline, regexDotAll) {
        DevUtilsEngine.testRegex(regexPattern, regexText, regexIgnoreCase, regexMultiline, regexDotAll)
    }
    val jsonResult = remember(jsonRaw, jsonIndent) {
        DevUtilsEngine.formatJson(jsonRaw, indentSpaces = jsonIndent)
    }
    val cronResult = remember(cronExpr) {
        DevUtilsEngine.parseCron(cronExpr)
    }

    LaunchedEffect(activeTab, regexPattern, regexResult, jsonResult, jsonMinify, cronExpr, cronResult) {
        when (activeTab) {
            DevUtilsTab.REGEX -> {
                val rows = mutableListOf(
                    "Pattern" to regexPattern,
                    "Flags" to buildString {
                        if (regexIgnoreCase) append("i")
                        if (regexMultiline) append("m")
                        if (regexDotAll) append("s")
                    }.ifEmpty { "none" },
                    "Matches" to if (regexResult.error != null) "Error: ${regexResult.error}" else "${regexResult.matches.size} match(es)"
                )
                regexResult.matches.take(15).forEach { m ->
                    val grpNote = if (m.groups.isNotEmpty()) "  groups=[${m.groups.joinToString(", ")}]" else ""
                    rows += "Match #${m.index} [${m.start}..${m.end}]" to "${m.value}$grpNote"
                }
                onReportSnapshot(rows, "Regex Engine (java.util.regex) • Match highlights & capture groups")
            }
            DevUtilsTab.JSON -> {
                val rows = if (jsonResult.error != null) {
                    listOf("Validation" to "INVALID", "Error" to jsonResult.error)
                } else {
                    listOf(
                        "Validation" to "VALID (RFC 8259)",
                        "Keys" to jsonResult.keyCount.toString(),
                        "Objects" to jsonResult.objectCount.toString(),
                        "Arrays" to jsonResult.arrayCount.toString(),
                        "Max Depth" to jsonResult.maxDepth.toString(),
                        "Mode" to if (jsonMinify) "Minified" else "Pretty ($jsonIndent spaces)"
                    )
                }
                onReportSnapshot(rows, "JSON RFC 8259 Structural Validation & Formatting")
            }
            DevUtilsTab.CRON -> {
                val rows = mutableListOf(
                    "Expression" to cronExpr,
                    "Status" to if (cronResult.isValid) "VALID" else "INVALID: ${cronResult.error}"
                )
                if (cronResult.isValid) {
                    rows += "Schedule" to cronResult.description
                    cronResult.fieldBreakdown.forEach { (k, v) -> rows += k to v }
                    cronResult.nextRuns.forEachIndexed { i, r -> rows += "Next Run #${i + 1}" to r }
                }
                onReportSnapshot(rows, "5-Field Cron: minute  hour  day-of-month  month  day-of-week")
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("cse_dev_utils_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Pinned tab selector outside scroll container
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DevUtilsTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag(tab.tag)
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
                DevUtilsTab.REGEX -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DevUtilsEngine.regexPresets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    regexPattern = preset.pattern
                                    regexText = preset.sampleText
                                    regexIgnoreCase = preset.ignoreCase
                                },
                                label = { Text(preset.label, maxLines = 1) },
                                modifier = Modifier.testTag("regex_preset_${preset.id}")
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
                            OutlinedTextField(
                                value = regexPattern,
                                onValueChange = { regexPattern = it },
                                label = { Text("Regex Pattern") },
                                singleLine = true,
                                isError = regexResult.error != null,
                                supportingText = regexResult.error?.let { err -> { Text(err) } },
                                trailingIcon = {
                                    CopyIconButton(textToCopy = regexPattern, contentDescription = "Copy regex pattern")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("regex_pattern_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = regexIgnoreCase,
                                    onClick = { regexIgnoreCase = !regexIgnoreCase },
                                    label = { Text("Ignore Case (i)") }
                                )
                                FilterChip(
                                    selected = regexMultiline,
                                    onClick = { regexMultiline = !regexMultiline },
                                    label = { Text("Multiline (m)") }
                                )
                                FilterChip(
                                    selected = regexDotAll,
                                    onClick = { regexDotAll = !regexDotAll },
                                    label = { Text("DotAll (s)") }
                                )
                            }

                            OutlinedTextField(
                                value = regexText,
                                onValueChange = { regexText = it },
                                label = { Text("Test Input String") },
                                minLines = 3,
                                maxLines = 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("regex_text_input")
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("regex_matches_card")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Matches", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (regexResult.matches.isNotEmpty()) labColors.logicHigh.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Text(
                                        text = "${regexResult.matches.size} found",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (regexResult.matches.isNotEmpty()) labColors.logicHigh
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (regexResult.matches.isEmpty()) {
                                Text(
                                    text = regexResult.error ?: "No matches in test text.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                regexResult.matches.forEach { m ->
                                    CopyableMonoRow(
                                        label = "#${m.index} [${m.start}..${m.end}]" +
                                            if (m.groups.isNotEmpty()) "  •  Groups: ${m.groups.joinToString(", ")}" else "",
                                        value = m.value,
                                        valueColor = MaterialTheme.colorScheme.primary
                                    )
                                    if (m.index < regexResult.matches.size) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                                    }
                                }
                            }
                        }
                    }
                }

                DevUtilsTab.JSON -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DevUtilsEngine.jsonPresets.forEach { preset ->
                            AssistChip(
                                onClick = { jsonRaw = preset.raw },
                                label = { Text(preset.label, maxLines = 1) },
                                modifier = Modifier.testTag("json_preset_${preset.id}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = !jsonMinify && jsonIndent == 2,
                            onClick = { jsonMinify = false; jsonIndent = 2 },
                            label = { Text("Pretty 2-sp") }
                        )
                        FilterChip(
                            selected = !jsonMinify && jsonIndent == 4,
                            onClick = { jsonMinify = false; jsonIndent = 4 },
                            label = { Text("Pretty 4-sp") }
                        )
                        FilterChip(
                            selected = jsonMinify,
                            onClick = { jsonMinify = true },
                            label = { Text("Minify") },
                            modifier = Modifier.testTag("json_minify_chip")
                        )
                    }

                    OutlinedTextField(
                        value = jsonRaw,
                        onValueChange = { jsonRaw = it },
                        label = { Text("Raw JSON Input") },
                        minLines = 4,
                        maxLines = 8,
                        isError = jsonResult.error != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("json_raw_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(
                            1.dp,
                            if (jsonResult.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("json_output_card")
                    ) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = if (jsonResult.error == null) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                                        contentDescription = null,
                                        tint = if (jsonResult.error == null) labColors.logicHigh else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (jsonResult.error == null) "Valid JSON" else "Syntax Error",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (jsonResult.error == null) labColors.logicHigh else MaterialTheme.colorScheme.error
                                    )
                                }
                                val displayText = if (jsonMinify) jsonResult.minified else jsonResult.formatted
                                if (displayText != null) {
                                    CopyIconButton(
                                        textToCopy = displayText,
                                        contentDescription = "Copy formatted JSON",
                                        testTag = "copy_json_output_btn"
                                    )
                                }
                            }

                            if (jsonResult.error != null) {
                                Text(
                                    text = jsonResult.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Text(
                                    text = "${jsonResult.keyCount} keys  •  ${jsonResult.objectCount} objects  •  ${jsonResult.arrayCount} arrays  •  depth ${jsonResult.maxDepth}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                val displayText = (if (jsonMinify) jsonResult.minified else jsonResult.formatted).orEmpty()
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = displayText,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                DevUtilsTab.CRON -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DevUtilsEngine.cronPresets.forEach { preset ->
                            AssistChip(
                                onClick = { cronExpr = preset.expression },
                                label = { Text(preset.label, maxLines = 1) },
                                modifier = Modifier.testTag("cron_preset_${preset.id}")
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
                            OutlinedTextField(
                                value = cronExpr,
                                onValueChange = { cronExpr = it },
                                label = { Text("5-Field Cron Expression") },
                                placeholder = { Text("MIN HR DOM MON DOW") },
                                singleLine = true,
                                isError = !cronResult.isValid,
                                supportingText = { Text(cronResult.error ?: "Format: minute  hour  day-of-month  month  day-of-week") },
                                trailingIcon = {
                                    CopyIconButton(textToCopy = cronExpr, contentDescription = "Copy cron expression")
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("cron_expr_input")
                            )

                            if (cronResult.isValid) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "HUMAN SCHEDULE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = cronResult.description,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (cronResult.isValid) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cron_runs_card")
                        ) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text("Next 5 Scheduled Runs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                cronResult.nextRuns.forEachIndexed { idx, ts ->
                                    CopyableMonoRow(
                                        label = "Run #${idx + 1}",
                                        value = ts
                                    )
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Field Breakdown", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                cronResult.fieldBreakdown.forEach { (field, desc) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(field, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(desc, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Medium)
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
