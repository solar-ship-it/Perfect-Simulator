package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.CseNetworkingEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun AsciiTextEncodingConverterPane(
    onReportSnapshot: (List<Pair<String, String>>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Text->All, 1 = Base64->Text, 2 = Hex->Text
    var inputText by remember { mutableStateOf("Hello, CSE!") }

    val decoded = when (mode) {
        0 -> inputText
        1 -> CseNetworkingEngine.decodeBase64ToText(inputText)
        else -> CseNetworkingEngine.decodeHexToText(inputText)
    }
    val hex = decoded?.let { CseNetworkingEngine.encodeTextToHex(it) } ?: "Invalid input"
    val bin = decoded?.let { CseNetworkingEngine.encodeTextToBinary(it) } ?: "Invalid input"
    val decBytes = decoded?.let { CseNetworkingEngine.encodeTextToDecimalBytes(it) } ?: "Invalid input"
    val base64 = decoded?.let { CseNetworkingEngine.encodeTextToBase64(it) } ?: "Invalid input"

    LaunchedEffect(decoded, hex, base64) {
        if (decoded != null) {
            onReportSnapshot(
                listOf(
                    "UTF-8 Text" to decoded,
                    "Bytes" to "${decoded.toByteArray(Charsets.UTF_8).size}",
                    "HEX" to hex,
                    "Base64" to base64,
                    "Decimal Bytes" to decBytes,
                    "Binary" to bin
                )
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
            .testTag("ascii_encoding_converter_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(selected = mode == 0, onClick = { mode = 0; inputText = decoded ?: "Hello" }, label = { Text("Text → All") })
            FilterChip(selected = mode == 1, onClick = { mode = 1; inputText = decoded?.let { CseNetworkingEngine.encodeTextToBase64(it) } ?: "" }, label = { Text("Base64 → Text") })
            FilterChip(selected = mode == 2, onClick = { mode = 2; inputText = decoded?.let { CseNetworkingEngine.encodeTextToHex(it) } ?: "" }, label = { Text("Hex → Text") })
        }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = {
                Text(
                    when (mode) {
                        0 -> "Plain Text (ASCII / UTF-8)"
                        1 -> "Base64 String"
                        else -> "Hex Bytes (e.g. 48 65 6C 6C 6F)"
                    }
                )
            },
            isError = decoded == null,
            minLines = 2,
            maxLines = 4,
            modifier = Modifier.fillMaxWidth().testTag("encoding_input")
        )

        EncodingOutputBox("UTF-8 Text", decoded ?: "Invalid input")
        EncodingOutputBox("Hexadecimal Bytes", hex)
        EncodingOutputBox("Base64", base64)
        EncodingOutputBox("Decimal Bytes (ASCII)", decBytes)
        EncodingOutputBox("Binary (8-bit UTF-8)", bin)
    }
}

@Composable
private fun EncodingOutputBox(title: String, value: String) {
    val copyTag = remember(title) {
        "copy_conv_" + title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
    }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily)
            }
            CopyIconButton(
                textToCopy = value,
                contentDescription = "Copy $title",
                testTag = copyTag
            )
        }
    }
}

@Composable
fun Ipv4QuickConverterPane(
    onReportSnapshot: (List<Pair<String, String>>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var ipInput by remember { mutableStateOf("192.168.1.1") }
    var prefixInput by remember { mutableFloatStateOf(24f) }
    val info = remember(ipInput, prefixInput) {
        CseNetworkingEngine.analyzeSubnet(ipInput, prefixInput.toInt())
    }

    LaunchedEffect(info) {
        if (info != null) {
            onReportSnapshot(
                listOf(
                    "IPv4" to "${info.ipAddress}/${info.prefixLength}",
                    "Binary IP" to info.ipBinary,
                    "Hex" to info.ipHex,
                    "Decimal (uint32)" to info.ipDecimal.toString(),
                    "Subnet Mask" to info.subnetMask,
                    "Mask Binary" to info.maskBinary,
                    "Scope" to info.scopeLabel
                )
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
            .testTag("ipv4_quick_converter_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = ipInput,
            onValueChange = { ipInput = it },
            label = { Text("IPv4 Address") },
            singleLine = true,
            isError = info == null,
            modifier = Modifier.fillMaxWidth().testTag("ipv4_conv_input")
        )
        Text("CIDR Prefix: /${prefixInput.toInt()}", style = MaterialTheme.typography.labelMedium)
        Slider(value = prefixInput, onValueChange = { prefixInput = it }, valueRange = 0f..32f, steps = 31)

        if (info != null) {
            EncodingOutputBox("32-Bit Binary IP", info.ipBinary)
            EncodingOutputBox("Hexadecimal (uint32)", info.ipHex)
            EncodingOutputBox("Decimal Integer", info.ipDecimal.toString())
            EncodingOutputBox("Subnet Mask / Wildcard", "${info.subnetMask}  /  ${info.wildcardMask}")
            EncodingOutputBox("Network / Broadcast", "${info.networkAddress}  –  ${info.broadcastAddress}")
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${info.ipClass} • ${info.scopeLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "${CseNetworkingEngine.formatCompactCount(info.usableHosts)} hosts",
                        fontFamily = JetBrainsMonoFontFamily,
                        color = labColors.logicHigh,
                        fontWeight = FontWeight.Bold
                    )
                    CopyIconButton(
                        textToCopy = "${info.ipAddress}/${info.prefixLength} • ${info.ipClass} • ${info.scopeLabel} • ${CseNetworkingEngine.formatCompactCount(info.usableHosts)} usable hosts",
                        contentDescription = "Copy subnet summary",
                        testTag = "copy_ipv4_summary_btn"
                    )
                }
            }
        }
    }
}
