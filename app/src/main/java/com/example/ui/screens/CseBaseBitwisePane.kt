package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.BitwiseOp
import com.example.domain.calculators.CseNetworkingEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun CseBaseBitwisePane(
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var floatMode by remember { mutableStateOf(false) }
    var bitWidth by remember { mutableIntStateOf(16) }
    var inputRadix by remember { mutableIntStateOf(10) }
    var valueAText by remember { mutableStateOf("170") }
    var valueBText by remember { mutableStateOf("15") }
    var activeOp by remember { mutableStateOf(BitwiseOp.AND) }
    var floatInputText by remember { mutableStateOf("3.14159") }

    val mask = CseNetworkingEngine.maskForBitWidth(bitWidth)
    val valA = (CseNetworkingEngine.parseUnsignedValue(valueAText, inputRadix) ?: 0uL) and mask
    val valB = (CseNetworkingEngine.parseUnsignedValue(valueBText, inputRadix) ?: 0uL) and mask
    val result = CseNetworkingEngine.computeBitwise(valA, valB, activeOp, bitWidth)
    val signedA = CseNetworkingEngine.toSignedTwosComplement(valA, bitWidth)
    val signedRes = CseNetworkingEngine.toSignedTwosComplement(result, bitWidth)
    val floatVal = floatInputText.toFloatOrNull()
    val floatInfo = remember(floatVal) { floatVal?.let { CseNetworkingEngine.breakdownFloat32(it) } }

    LaunchedEffect(floatMode, bitWidth, valA, valB, activeOp, result, floatInfo) {
        if (!floatMode) {
            onReportSnapshot(
                listOf(
                    "Bit Width" to "$bitWidth-bit",
                    "A (DEC / HEX)" to "$valA / 0x${CseNetworkingEngine.formatHexPadded(valA, bitWidth)}",
                    "A (Signed)" to signedA.toString(),
                    "B (DEC / HEX)" to "$valB / 0x${CseNetworkingEngine.formatHexPadded(valB, bitWidth)}",
                    "Operation" to "${activeOp.label} (${activeOp.symbol})",
                    "Result (DEC)" to result.toString(),
                    "Result (HEX)" to "0x${CseNetworkingEngine.formatHexPadded(result, bitWidth)}",
                    "Result (BIN)" to CseNetworkingEngine.formatBinaryGrouped(result, bitWidth)
                ),
                "Two's Complement signed range: -2^(W-1) .. 2^(W-1)-1"
            )
        } else if (floatInfo != null) {
            onReportSnapshot(
                listOf(
                    "Float32 Value" to floatInfo.value.toString(),
                    "Hex" to floatInfo.bitsHex,
                    "Sign (1b)" to floatInfo.signBit,
                    "Exponent (8b)" to "${floatInfo.exponentBits} (raw ${floatInfo.exponentRaw}, exp ${floatInfo.exponentUnbiased})",
                    "Mantissa (23b)" to floatInfo.mantissaBits
                ),
                "Value = (-1)^S × (1.M) × 2^(E - 127)"
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("cse_base_bitwise_pane"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = !floatMode,
                onClick = { floatMode = false },
                label = { Text("Base & Bitwise") },
                modifier = Modifier.testTag("base_mode_int_chip")
            )
            FilterChip(
                selected = floatMode,
                onClick = { floatMode = true },
                label = { Text("IEEE 754 Float32") },
                modifier = Modifier.testTag("base_mode_float_chip")
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

        if (!floatMode) {
            // Bit Width + Input Radix selectors
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(8, 16, 32, 64).forEach { w ->
                    FilterChip(
                        selected = bitWidth == w,
                        onClick = { bitWidth = w },
                        label = { Text("${w}-bit", fontFamily = JetBrainsMonoFontFamily) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    Triple("Mask 0x0F", "255", "15"),
                    Triple("Flag Toggle", "170", "85"),
                    Triple("Byte Swap", "4660", "255"),
                    Triple("Shift <<4", "13", "4")
                ).forEach { (label, a, b) ->
                    AssistChip(
                        onClick = {
                            inputRadix = 10
                            valueAText = a
                            valueBText = b
                            activeOp = when (label) {
                                "Flag Toggle" -> BitwiseOp.XOR
                                "Shift <<4" -> BitwiseOp.SHL
                                else -> BitwiseOp.AND
                            }
                        },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(10 to "DEC", 16 to "HEX", 2 to "BIN", 8 to "OCT").forEach { (r, label) ->
                    AssistChip(
                        onClick = {
                            valueAText = valA.toString(r).uppercase()
                            valueBText = valB.toString(r).uppercase()
                            inputRadix = r
                        },
                        label = { Text(if (inputRadix == r) "● $label" else label, fontFamily = JetBrainsMonoFontFamily) }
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
                        value = valueAText,
                        onValueChange = { valueAText = it },
                        label = { Text("Operand A (base $inputRadix)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bitwise_input_a")
                    )
                    if (activeOp != BitwiseOp.NOT) {
                        OutlinedTextField(
                            value = valueBText,
                            onValueChange = { valueBText = it },
                            label = {
                                Text(
                                    if (activeOp == BitwiseOp.SHL || activeOp == BitwiseOp.SHR) "Shift Amount"
                                    else "Operand B (base $inputRadix)"
                                )
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("bitwise_input_b")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        BitwiseOp.entries.forEach { op ->
                            FilterChip(
                                selected = activeOp == op,
                                onClick = { activeOp = op },
                                label = { Text("${op.symbol} ${op.label}", fontFamily = JetBrainsMonoFontFamily) },
                                modifier = Modifier.testTag("bitwise_op_${op.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            // Interactive bit toggle strip for Operand A (for 8-bit or low 8 bits of wider values)
            if (bitWidth <= 16) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Tap Bits to Toggle Operand A", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (bit in (bitWidth - 1) downTo 0) {
                                val isSet = ((valA shr bit) and 1uL) == 1uL
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isSet) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                                        .border(1.dp, if (isSet) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                        .clickable {
                                            val toggled = valA xor (1uL shl bit)
                                            valueAText = toggled.toString(inputRadix).uppercase()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        if (isSet) "1" else "0",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSet) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        "$bit",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Output card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("bitwise_result_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "A ${activeOp.symbol}${if (activeOp != BitwiseOp.NOT) " B" else ""} Result",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    BaseKvRow("Unsigned DEC", result.toString())
                    BaseKvRow("Signed (2's Comp)", signedRes.toString())
                    BaseKvRow("HEX", "0x${CseNetworkingEngine.formatHexPadded(result, bitWidth)}")
                    BaseKvRow("OCT", "0o${result.toString(8)}")
                    Text("BIN: ${CseNetworkingEngine.formatBinaryGrouped(result, bitWidth)}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = labColors.logicHigh)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Operand A Conversions", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    BaseKvRow("DEC (U / S)", "$valA / $signedA")
                    BaseKvRow("HEX / OCT", "0x${CseNetworkingEngine.formatHexPadded(valA, bitWidth)}  •  0o${valA.toString(8)}")
                }
            }
        } else {
            // IEEE 754 Float32 Inspector
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("3.14159", "-12.5", "0.1", "1.0", "255.75").forEach { preset ->
                    AssistChip(onClick = { floatInputText = preset }, label = { Text(preset, fontFamily = JetBrainsMonoFontFamily) })
                }
            }
            OutlinedTextField(
                value = floatInputText,
                onValueChange = { floatInputText = it },
                label = { Text("Float32 Decimal Value") },
                singleLine = true,
                isError = floatInfo == null,
                modifier = Modifier.fillMaxWidth().testTag("ieee754_float_input")
            )
            if (floatInfo != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("ieee754_result_card")
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            floatInfo.bitsHex,
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FloatFieldChip("SIGN (1b)", floatInfo.signBit, labColors.warningColor, Modifier.weight(0.6f))
                            FloatFieldChip("EXPONENT (8b)", floatInfo.exponentBits, MaterialTheme.colorScheme.primary, Modifier.weight(1.3f))
                        }
                        FloatFieldChip("MANTISSA / FRACTION (23b)", floatInfo.mantissaBits, labColors.logicHigh, Modifier.fillMaxWidth())
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        BaseKvRow("Raw Biased Exponent", "${floatInfo.exponentRaw} (bias 127)")
                        BaseKvRow("Unbiased Exponent", "${floatInfo.exponentUnbiased}")
                        BaseKvRow("Formula", "(-1)^${floatInfo.signBit} × 1.M × 2^${floatInfo.exponentUnbiased}")
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun FloatFieldChip(title: String, bits: String, accent: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = accent, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(2.dp))
            Text(bits, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun BaseKvRow(label: String, value: String) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(end = 8.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                value,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            )
            CopyIconButton(
                textToCopy = value,
                contentDescription = "Copy $label"
            )
        }
    }
}
