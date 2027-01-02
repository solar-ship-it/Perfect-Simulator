package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.delay
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.CalcInputField
import com.example.domain.calculators.EngineeringCalculatorSpec
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun ToolsPageSwitcher(
    isConvertersPage: Boolean,
    onSelectCalculators: () -> Unit,
    onSelectConverters: () -> Unit,
    modifier: Modifier = Modifier
) {
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        SegmentedButton(
            selected = !isConvertersPage,
            onClick = { if (isConvertersPage) onSelectCalculators() },
            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
            icon = {
                Icon(
                    Icons.Default.Calculate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.testTag("switch_to_calculators_btn")
        ) {
            Text("Calculators", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
        SegmentedButton(
            selected = isConvertersPage,
            onClick = { if (!isConvertersPage) onSelectConverters() },
            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
            icon = {
                Icon(
                    Icons.Default.SwapHoriz,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            },
            modifier = Modifier.testTag("switch_to_converters_btn")
        ) {
            Text("Converters", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun CopyIconButton(
    textToCopy: String,
    contentDescription: String = "Copy value",
    testTag: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onCopied: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    val haptics = LocalHapticFeedback.current
    val labColors = LocalLabColors.current
    var copied by remember(textToCopy) { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1400L)
            copied = false
        }
    }

    IconButton(
        onClick = {
            clipboard.setText(AnnotatedString(textToCopy))
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            copied = true
            onCopied?.invoke()
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .let { if (testTag != null) it.testTag(testTag) else it }
    ) {
        Icon(
            imageVector = if (copied) Icons.Default.Check else Icons.Default.ContentCopy,
            contentDescription = if (copied) "Copied" else contentDescription,
            tint = if (copied) labColors.logicHigh else tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun CopyableMonoRow(
    label: String,
    value: String,
    copyTestTag: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium,
                color = valueColor
            )
        }
        CopyIconButton(
            textToCopy = value,
            contentDescription = "Copy $label",
            testTag = copyTestTag
        )
    }
}

@Composable
fun SingleToolHeaderBar(
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    backTestTag: String,
    onShowFormula: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
    onShareReport: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    onToggleFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag(backTestTag)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to grid"
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onToggleFavorite != null) {
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tool_favorite_btn")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFavorite) "Unpin tool from Home" else "Pin tool to Home",
                    tint = if (isFavorite) labColors.warningColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (onShowFormula != null) {
            IconButton(
                onClick = onShowFormula,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tool_formula_btn")
            ) {
                Text(
                    text = "f(x)",
                    style = MaterialTheme.typography.titleMedium,
                    fontStyle = FontStyle.Italic,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (onShareReport != null) {
            IconButton(
                onClick = onShareReport,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tool_share_report_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Share,
                    contentDescription = "Share PDF lab report"
                )
            }
        }
        if (onShowInfo != null) {
            IconButton(
                onClick = onShowInfo,
                modifier = Modifier.minimumInteractiveComponentSize().testTag("tool_info_btn")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = "Tool info and reset"
                )
            }
        }
    }
}

@Composable
fun EngineeringGridCard(
    title: String,
    badge: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    isFeatured: Boolean = false,
    isFavorite: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = if (isFeatured) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isFeatured) 1.5.dp else 1.dp,
            color = if (isFeatured) accentColor.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = 132.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(13.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    if (isFavorite) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = "Pinned tool",
                            tint = labColors.warningColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal data class UnitScaleOption(
    val symbol: String,
    val multiplier: Double,
    val label: String = symbol
)

private fun scaleOptionsForUnit(baseUnit: String): List<UnitScaleOption> = when (baseUnit) {
    "V" -> listOf(
        UnitScaleOption("mV", 1e-3, "Millivolt (mV)"),
        UnitScaleOption("V", 1.0, "Volt (V)"),
        UnitScaleOption("kV", 1e3, "Kilovolt (kV)")
    )
    "kV" -> listOf(
        UnitScaleOption("V", 1e-3, "Volt (V)"),
        UnitScaleOption("kV", 1.0, "Kilovolt (kV)")
    )
    "A" -> listOf(
        UnitScaleOption("mA", 1e-3, "Milliampere (mA)"),
        UnitScaleOption("A", 1.0, "Ampere (A)"),
        UnitScaleOption("kA", 1e3, "Kiloampere (kA)")
    )
    "W" -> listOf(
        UnitScaleOption("mW", 1e-3, "Milliwatt (mW)"),
        UnitScaleOption("W", 1.0, "Watt (W)"),
        UnitScaleOption("kW", 1e3, "Kilowatt (kW)"),
        UnitScaleOption("MW", 1e6, "Megawatt (MW)")
    )
    "kW" -> listOf(
        UnitScaleOption("W", 1e-3, "Watt (W)"),
        UnitScaleOption("kW", 1.0, "Kilowatt (kW)"),
        UnitScaleOption("MW", 1e3, "Megawatt (MW)")
    )
    "VA" -> listOf(
        UnitScaleOption("VA", 1.0, "Volt-Ampere (VA)"),
        UnitScaleOption("kVA", 1e3, "Kilovolt-Ampere (kVA)")
    )
    "kVA" -> listOf(
        UnitScaleOption("VA", 1e-3, "Volt-Ampere (VA)"),
        UnitScaleOption("kVA", 1.0, "Kilovolt-Ampere (kVA)"),
        UnitScaleOption("MVA", 1e3, "Megavolt-Ampere (MVA)")
    )
    "Ω" -> listOf(
        UnitScaleOption("mΩ", 1e-3, "Milliohm (mΩ)"),
        UnitScaleOption("Ω", 1.0, "Ohm (Ω)"),
        UnitScaleOption("kΩ", 1e3, "Kilohm (kΩ)"),
        UnitScaleOption("MΩ", 1e6, "Megohm (MΩ)")
    )
    "µF" -> listOf(
        UnitScaleOption("pF", 1e-6, "Picofarad (pF)"),
        UnitScaleOption("nF", 1e-3, "Nanofarad (nF)"),
        UnitScaleOption("µF", 1.0, "Microfarad (µF)"),
        UnitScaleOption("mF", 1e3, "Millifarad (mF)")
    )
    "nF" -> listOf(
        UnitScaleOption("pF", 1e-3, "Picofarad (pF)"),
        UnitScaleOption("nF", 1.0, "Nanofarad (nF)"),
        UnitScaleOption("µF", 1e3, "Microfarad (µF)")
    )
    "mH" -> listOf(
        UnitScaleOption("µH", 1e-3, "Microhenry (µH)"),
        UnitScaleOption("mH", 1.0, "Millihenry (mH)"),
        UnitScaleOption("H", 1e3, "Henry (H)")
    )
    "µH" -> listOf(
        UnitScaleOption("nH", 1e-3, "Nanohenry (nH)"),
        UnitScaleOption("µH", 1.0, "Microhenry (µH)"),
        UnitScaleOption("mH", 1e3, "Millihenry (mH)")
    )
    "Hz" -> listOf(
        UnitScaleOption("Hz", 1.0, "Hertz (Hz)"),
        UnitScaleOption("kHz", 1e3, "Kilohertz (kHz)"),
        UnitScaleOption("MHz", 1e6, "Megahertz (MHz)")
    )
    "kHz" -> listOf(
        UnitScaleOption("Hz", 1e-3, "Hertz (Hz)"),
        UnitScaleOption("kHz", 1.0, "Kilohertz (kHz)"),
        UnitScaleOption("MHz", 1e3, "Megahertz (MHz)")
    )
    "MHz" -> listOf(
        UnitScaleOption("kHz", 1e-3, "Kilohertz (kHz)"),
        UnitScaleOption("MHz", 1.0, "Megahertz (MHz)"),
        UnitScaleOption("GHz", 1e3, "Gigahertz (GHz)")
    )
    "J" -> listOf(
        UnitScaleOption("J", 1.0, "Joule (J)"),
        UnitScaleOption("kJ", 1e3, "Kilojoule (kJ)")
    )
    "Wh" -> listOf(
        UnitScaleOption("Wh", 1.0, "Watt-hour (Wh)"),
        UnitScaleOption("kWh", 1e3, "Kilowatt-hour (kWh)")
    )
    "kWh" -> listOf(
        UnitScaleOption("Wh", 1e-3, "Watt-hour (Wh)"),
        UnitScaleOption("kWh", 1.0, "Kilowatt-hour (kWh)"),
        UnitScaleOption("MWh", 1e3, "Megawatt-hour (MWh)")
    )
    "m" -> listOf(
        UnitScaleOption("m", 1.0, "Meter (m)"),
        UnitScaleOption("km", 1e3, "Kilometer (km)")
    )
    else -> emptyList()
}

private data class RadioOptionItem(val value: Double, val label: String)

private data class DiscreteRadioGroupSpec(
    val fieldKey: String,
    val title: String,
    val options: List<RadioOptionItem>
)

private fun detectRadioGroup(field: CalcInputField): DiscreteRadioGroupSpec? = when {
    field.key == "phase" && field.label.contains("1=DC") -> DiscreteRadioGroupSpec(
        fieldKey = "phase",
        title = "Current type:",
        options = listOf(
            RadioOptionItem(1.0, "Direct current"),
            RadioOptionItem(2.0, "Alternating single-phase"),
            RadioOptionItem(3.0, "Alternating three-phase")
        )
    )
    field.key == "phase" -> DiscreteRadioGroupSpec(
        fieldKey = "phase",
        title = "Phase system:",
        options = listOf(
            RadioOptionItem(2.0, "Alternating single-phase"),
            RadioOptionItem(3.0, "Alternating three-phase")
        )
    )
    field.key == "fullWave" -> DiscreteRadioGroupSpec(
        fieldKey = "fullWave",
        title = "Rectifier type:",
        options = listOf(
            RadioOptionItem(1.0, "Full-wave bridge"),
            RadioOptionItem(0.0, "Half-wave rectifier")
        )
    )
    field.key == "isAl" -> DiscreteRadioGroupSpec(
        fieldKey = "isAl",
        title = "Conductor material:",
        options = listOf(
            RadioOptionItem(0.0, "Copper (Cu)"),
            RadioOptionItem(1.0, "Aluminum (Al)")
        )
    )
    else -> null
}

private enum class OhmsWheelPair(
    val label: String,
    val key1: String,
    val key2: String
) {
    V_R("Voltage / Resistance", "v", "r"),
    V_I("Voltage / Current", "v", "i"),
    V_P("Voltage / Power", "v", "p"),
    I_R("Current / Resistance", "i", "r"),
    I_P("Current / Power", "i", "p"),
    R_P("Resistance / Power", "r", "p")
}

@Composable
internal fun SampleUnderlineInputRow(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    unitText: String = "",
    unitOptions: List<UnitScaleOption> = emptyList(),
    selectedUnitSymbol: String = unitText,
    onSelectUnit: (UnitScaleOption) -> Unit = {},
    inputTestTag: String,
    unitDropdownTestTag: String? = null,
    onSubmitAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var isFocused by remember { mutableStateOf(false) }
    var unitMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = if (label.endsWith(":")) label else "$label:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.36f)
        )

        Column(
            modifier = Modifier.weight(0.36f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = TextStyle(
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = MaterialTheme.typography.titleMedium.fontSize,
                    lineHeight = MaterialTheme.typography.titleMedium.lineHeight,
                    fontWeight = FontWeight.Medium,
                    fontFamily = JetBrainsMonoFontFamily,
                    textAlign = TextAlign.Center
                ),
                cursorBrush = SolidColor(labColors.voltagePositive),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = if (onSubmitAction != null) ImeAction.Done else ImeAction.Next
                ),
                keyboardActions = KeyboardActions(
                    onDone = { onSubmitAction?.invoke() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag(inputTestTag)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (isFocused) 2.dp else 1.dp)
                    .background(
                        if (isFocused) labColors.voltagePositive
                        else MaterialTheme.colorScheme.outline
                    )
            )
        }

        Box(
            modifier = Modifier.weight(0.28f),
            contentAlignment = Alignment.CenterEnd
        ) {
            if (unitOptions.size > 1) {
                Box {
                    Row(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable { unitMenuExpanded = true }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                            .let { m -> if (unitDropdownTestTag != null) m.testTag(unitDropdownTestTag) else m },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = selectedUnitSymbol,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select unit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = unitMenuExpanded,
                        onDismissRequest = { unitMenuExpanded = false }
                    ) {
                        unitOptions.forEach { opt ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = opt.label,
                                        fontWeight = if (opt.symbol == selectedUnitSymbol) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSelectUnit(opt)
                                    unitMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            } else if (unitText.isNotBlank()) {
                Text(
                    text = unitText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
}

@Composable
internal fun SampleActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(6.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
            modifier = modifier.defaultMinSize(minWidth = 172.dp, minHeight = 46.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun SampleFramedResultBox(
    lines: List<String>,
    highlighted: Boolean = false,
    resultTestTag: String? = null,
    onLineClick: ((Int, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) labColors.voltagePositive else MaterialTheme.colorScheme.outline,
        label = "resultBorder"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f))
    ) {
        HorizontalDivider(thickness = 1.dp, color = borderColor)
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 48.dp, top = 18.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (lines.size <= 1) {
                    Text(
                        text = lines.firstOrNull().orEmpty(),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = labColors.voltagePositive,
                        textAlign = TextAlign.Center,
                        modifier = if (resultTestTag != null) Modifier.testTag(resultTestTag) else Modifier
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = if (resultTestTag != null) Modifier.testTag(resultTestTag) else Modifier
                    ) {
                        lines.forEachIndexed { idx, line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = if (idx == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                                fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                                color = if (idx == 0) labColors.voltagePositive else MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .let { m ->
                                        if (onLineClick != null) m.clickable { onLineClick(idx, line) }.padding(vertical = 2.dp)
                                        else m
                                    }
                            )
                        }
                    }
                }
            }
            if (lines.isNotEmpty()) {
                CopyIconButton(
                    textToCopy = lines.joinToString("\n"),
                    contentDescription = "Copy result",
                    testTag = "copy_result_btn",
                    modifier = Modifier.align(Alignment.TopEnd)
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = borderColor)
    }
}

@Composable
fun SingleFormulaCalculatorView(
    spec: EngineeringCalculatorSpec,
    currency: AppCurrency = AppCurrency.BDT,
    onSetCurrency: (AppCurrency) -> Unit = {},
    showFormulaDialog: Boolean = false,
    onDismissFormulaDialog: () -> Unit = {},
    showInfoDialog: Boolean = false,
    onDismissInfoDialog: () -> Unit = {},
    onReportSnapshot: ((List<Pair<String, String>>, String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val supportsCurrency = spec.id in setOf("solar_roi", "electricity_cost", "energy_cost_calc")
    var activeCurrency by remember(spec.id, currency) { mutableStateOf(currency) }
    var resultHighlighted by remember(spec.id) { mutableStateOf(false) }

    val radioField = remember(spec.id) {
        spec.inputs.firstNotNullOfOrNull { f -> detectRadioGroup(f)?.let { f to it } }
    }
    var selectedOhmsPair by remember(spec.id) { mutableStateOf(OhmsWheelPair.V_R) }
    var ohmsPairMenuExpanded by remember(spec.id) { mutableStateOf(false) }

    val inputValues = remember(spec.id) {
        mutableStateMapOf<String, String>().apply {
            spec.inputs.forEach { f ->
                val initial = when {
                    supportsCurrency && f.key == "rate" -> formatDefaultInput(currency.defaultTariffPerKwh)
                    supportsCurrency && f.key == "importRate" -> formatDefaultInput(currency.defaultTariffPerKwh)
                    supportsCurrency && f.key == "exportRate" -> formatDefaultInput(currency.defaultExportTariffPerKwh)
                    supportsCurrency && f.key == "installCost" -> formatDefaultInput(10.0 * currency.defaultSolarCostPerKw)
                    else -> formatDefaultInput(f.defaultValue)
                }
                put(f.key, initial)
            }
        }
    }

    // Track per-field selected display scale option (defaults to base unit)
    val selectedScales = remember(spec.id) {
        mutableStateMapOf<String, UnitScaleOption>()
    }

    val currentPhaseVal = inputValues["phase"]?.toDoubleOrNull() ?: 2.0
    val isDcPhase = radioField?.second?.fieldKey == "phase" && currentPhaseVal.toInt() == 1

    val visibleFields = remember(spec.id, isDcPhase, selectedOhmsPair) {
        spec.inputs.filter { f ->
            when {
                f.key == radioField?.second?.fieldKey -> false
                isDcPhase && f.key == "pf" -> false
                spec.id == "watts_volts_amps_ohms" -> f.key == selectedOhmsPair.key1 || f.key == selectedOhmsPair.key2
                else -> true
            }
        }
    }

    val numericMap = buildMap<String, Double> {
        spec.inputs.forEach { f ->
            val raw = inputValues[f.key]?.toDoubleOrNull() ?: f.defaultValue
            val mult = selectedScales[f.key]?.multiplier ?: 1.0
            if (spec.id == "watts_volts_amps_ohms" && f.key != selectedOhmsPair.key1 && f.key != selectedOhmsPair.key2) {
                put(f.key, 0.0)
            } else {
                put(f.key, raw * mult)
            }
        }
        if (supportsCurrency) {
            put("currencyOrdinal", activeCurrency.ordinal.toDouble())
        }
    }
    val output = remember(spec.id, numericMap) { spec.compute(numericMap) }
    val resultLines = remember(output.resultSummary) {
        output.resultSummary.split("|").map { it.trim() }.filter { it.isNotEmpty() }
    }

    LaunchedEffect(onReportSnapshot, spec.id, output, inputValues.toMap(), selectedScales.toMap()) {
        if (onReportSnapshot != null) {
            val rows = mutableListOf<Pair<String, String>>()
            spec.inputs.forEach { f ->
                val raw = inputValues[f.key] ?: formatDefaultInput(f.defaultValue)
                val unit = selectedScales[f.key]?.symbol ?: f.unit
                rows.add(f.label to if (unit.isNotBlank()) "$raw $unit" else raw)
            }
            resultLines.forEachIndexed { idx, line ->
                rows.add("Result ${idx + 1}" to line)
            }
            onReportSnapshot(rows, output.formula)
        }
    }

    val runAction: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        resultHighlighted = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 8.dp)
            .testTag("active_calculator_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Optional Phase / Mode Radio Group (just like Sample 2)
        radioField?.let { (field, groupSpec) ->
            val currentVal = inputValues[field.key]?.toDoubleOrNull() ?: field.defaultValue
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = groupSpec.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                groupSpec.options.forEach { opt ->
                    val isSelected = kotlin.math.abs(currentVal - opt.value) < 0.25
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable {
                                inputValues[field.key] = formatDefaultInput(opt.value)
                            }
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = { inputValues[field.key] = formatDefaultInput(opt.value) }
                        )
                        Text(
                            text = opt.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Ohm's Wheel Input-Pair Picker (just like Sample 2 "Inputs: Voltage / Power v")
        if (spec.id == "watts_volts_amps_ohms") {
            Row(
                modifier = Modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Inputs:",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.38f)
                )
                Box(modifier = Modifier.weight(0.62f)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp)
                            .clickable { ohmsPairMenuExpanded = true }
                            .padding(horizontal = 4.dp, vertical = 6.dp)
                            .testTag("ohms_inputs_selector"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = selectedOhmsPair.label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 4.dp)
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select input pair",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = ohmsPairMenuExpanded,
                        onDismissRequest = { ohmsPairMenuExpanded = false }
                    ) {
                        OhmsWheelPair.entries.forEach { pair ->
                            DropdownMenuItem(
                                text = { Text(pair.label) },
                                onClick = {
                                    selectedOhmsPair = pair
                                    if ((inputValues[pair.key1]?.toDoubleOrNull() ?: 0.0) <= 0.0) {
                                        inputValues[pair.key1] = when (pair.key1) {
                                            "v" -> "12"
                                            "i" -> "2"
                                            "r" -> "6"
                                            else -> "24"
                                        }
                                    }
                                    if ((inputValues[pair.key2]?.toDoubleOrNull() ?: 0.0) <= 0.0) {
                                        inputValues[pair.key2] = when (pair.key2) {
                                            "v" -> "12"
                                            "i" -> "2"
                                            "r" -> "6"
                                            else -> "24"
                                        }
                                    }
                                    ohmsPairMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Compact Currency Selector for tariff/cost calculators
        if (supportsCurrency) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Currency:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppCurrency.entries.forEach { cur ->
                    FilterChip(
                        selected = activeCurrency == cur,
                        onClick = {
                            activeCurrency = cur
                            if (inputValues.containsKey("rate")) {
                                inputValues["rate"] = formatDefaultInput(cur.defaultTariffPerKwh)
                            }
                            if (inputValues.containsKey("importRate")) {
                                inputValues["importRate"] = formatDefaultInput(cur.defaultTariffPerKwh)
                            }
                            if (inputValues.containsKey("exportRate")) {
                                inputValues["exportRate"] = formatDefaultInput(cur.defaultExportTariffPerKwh)
                            }
                            if (inputValues.containsKey("installCost")) {
                                val kw = inputValues["systemKw"]?.toDoubleOrNull() ?: 10.0
                                inputValues["installCost"] = formatDefaultInput(kw * cur.defaultSolarCostPerKw)
                            }
                            onSetCurrency(cur)
                        },
                        label = { Text(cur.shortLabel, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("formula_currency_${cur.code.lowercase()}")
                    )
                }
            }
        }

        // Clean single-line horizontal rows with underlined inputs + unit scale dropdown
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            visibleFields.forEach { field ->
                val baseUnit = if (supportsCurrency) {
                    field.unit.replace("৳", activeCurrency.unitSymbol)
                } else {
                    field.unit
                }
                val unitOpts = remember(baseUnit) { scaleOptionsForUnit(baseUnit) }
                val activeOpt = selectedScales[field.key]
                    ?: UnitScaleOption(baseUnit, 1.0, baseUnit)

                val cleanLabel = when {
                    field.key == "pf" || field.label.contains("Power Factor", ignoreCase = true) -> "Cos φ"
                    else -> field.label.substringBefore(" (").trim()
                }

                SampleUnderlineInputRow(
                    label = cleanLabel,
                    value = inputValues[field.key] ?: "",
                    onValueChange = {
                        inputValues[field.key] = it
                        resultHighlighted = false
                    },
                    unitText = baseUnit,
                    unitOptions = unitOpts,
                    selectedUnitSymbol = activeOpt.symbol,
                    onSelectUnit = { opt ->
                        selectedScales[field.key] = opt
                        resultHighlighted = false
                    },
                    inputTestTag = "calc_input_${field.key}",
                    onSubmitAction = runAction
                )
            }
        }

        // Centered Action Button (matches "CALCULATE" / "CONVERSION" in screenshots)
        SampleActionButton(
            text = if (spec.category == "Electrical Conversions") "CONVERSION" else "CALCULATE",
            onClick = runAction,
            modifier = Modifier.testTag("calc_action_btn")
        )

        // Framed Result Box (matches screenshot 1)
        SampleFramedResultBox(
            lines = resultLines,
            highlighted = resultHighlighted,
            resultTestTag = "calculator_result_text"
        )
    }

    if (showFormulaDialog) {
        AlertDialog(
            onDismissRequest = onDismissFormulaDialog,
            title = { Text("Formula & Steps") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = output.formula,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = LocalLabColors.current.currentFlow
                    )
                    if (output.steps.isNotEmpty()) {
                        HorizontalDivider()
                        output.steps.forEach { step ->
                            Text(
                                text = "• $step",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissFormulaDialog) { Text("Close") }
            }
        )
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = onDismissInfoDialog,
            title = { Text(spec.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Category: ${spec.category}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Enter values in the underlined fields and tap unit labels (e.g., V / kV, W / kW, mA / A) to change input scales directly.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        spec.inputs.forEach { inputValues[it.key] = formatDefaultInput(it.defaultValue) }
                        selectedScales.clear()
                        onDismissInfoDialog()
                    },
                    modifier = Modifier.testTag("reset_defaults_btn")
                ) {
                    Text("Reset Defaults")
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissInfoDialog) { Text("OK") }
            }
        )
    }
}

private fun formatDefaultInput(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
