package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.storage.LabChartSeries
import com.example.domain.calculators.CseNetworkingEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun CseNetworkLinkPane(
    onReportSnapshot: (List<Pair<String, String>>, String, String, List<LabChartSeries>) -> Unit = { _, _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    var tab by remember { mutableIntStateOf(0) } // 0 = Transfer & BDP, 1 = RF Link Budget

    // Transfer & BDP inputs
    var fileSizeText by remember { mutableStateOf("10") }
    var sizeUnitFactor by remember { mutableDoubleStateOf(1e9) } // GB decimal default
    var sizeUnitLabel by remember { mutableStateOf("GB") }
    var linkMbpsText by remember { mutableStateOf("1000") }
    var overheadPct by remember { mutableFloatStateOf(8f) }
    var rttMsText by remember { mutableStateOf("35") }

    // RF Link Budget inputs
    var freqGhzText by remember { mutableStateOf("5.8") }
    var distKmText by remember { mutableStateOf("2.0") }
    var txDbmText by remember { mutableStateOf("20") }
    var txGainText by remember { mutableStateOf("15") }
    var rxGainText by remember { mutableStateOf("15") }
    var rxSensDbmText by remember { mutableStateOf("-75") }

    val fileSize = fileSizeText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val linkMbps = linkMbpsText.toDoubleOrNull()?.coerceAtLeast(0.001) ?: 100.0
    val rttMs = rttMsText.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 10.0
    val transfer = remember(fileSize, sizeUnitFactor, linkMbps, overheadPct) {
        CseNetworkingEngine.computeTransferTime(fileSize, sizeUnitFactor, linkMbps, overheadPct.toDouble())
    }
    val bdpKb = (linkMbps * 1e6 * (rttMs / 1000.0) / 8.0) / 1024.0
    val shannonMbps = CseNetworkingEngine.computeShannonCapacityMbps(20.0, 25.0)

    val freqGhz = freqGhzText.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 5.8
    val distKm = distKmText.toDoubleOrNull()?.coerceAtLeast(0.01) ?: 2.0
    val txDbm = txDbmText.toDoubleOrNull() ?: 20.0
    val txGain = txGainText.toDoubleOrNull() ?: 15.0
    val rxGain = rxGainText.toDoubleOrNull() ?: 15.0
    val rxSens = rxSensDbmText.toDoubleOrNull() ?: -75.0
    val linkBudget = remember(freqGhz, distKm, txDbm, txGain, rxGain, rxSens) {
        CseNetworkingEngine.computeLinkBudget(freqGhz, distKm, txDbm, txGain, rxGain, 3.0, rxSens)
    }

    LaunchedEffect(tab, transfer, bdpKb, linkBudget) {
        if (tab == 0) {
            onReportSnapshot(
                listOf(
                    "File Size" to "$fileSizeText $sizeUnitLabel",
                    "Link Speed" to "$linkMbpsText Mbps",
                    "Protocol Overhead" to "${overheadPct.roundToInt()}%",
                    "Transfer Time" to transfer.formattedDuration,
                    "Effective Throughput" to "${String.format("%.2f", transfer.throughputMBps)} MB/s",
                    "TCP BDP @ ${rttMs}ms" to "${String.format("%.1f", bdpKb)} KB",
                    "20MHz / 25dB Shannon" to "${String.format("%.1f", shannonMbps)} Mbps"
                ),
                "Time = (Bytes · 8) / (BW · (1 - Overhead))  |  BDP = BW · RTT",
                "",
                emptyList()
            )
        } else {
            onReportSnapshot(
                listOf(
                    "Carrier Freq" to "$freqGhz GHz",
                    "Distance" to "$distKm km",
                    "EIRP" to "${String.format("%.1f", linkBudget.eirpDbm)} dBm",
                    "FSPL" to "${String.format("%.1f", linkBudget.fsplDb)} dB",
                    "Rx Power" to "${String.format("%.1f", linkBudget.rxPowerDbm)} dBm",
                    "Fade Margin" to "${String.format("%.1f", linkBudget.fadeMarginDb)} dB (${linkBudget.statusLabel})"
                ),
                "FSPL = 20·log10(d_km) + 20·log10(f_GHz) + 92.45",
                "Rx Power vs Distance (dBm)",
                listOf(
                    LabChartSeries(
                        "Rx (dBm)",
                        android.graphics.Color.rgb(16, 185, 129),
                        linkBudget.distanceCurve
                    )
                )
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
            .testTag("cse_network_link_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text("Transfer & TCP BDP") },
                modifier = Modifier.testTag("link_tab_transfer")
            )
            FilterChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = { Text("RF Link Budget (FSPL)") },
                modifier = Modifier.testTag("link_tab_rf")
            )
        }

        if (tab == 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fileSizeText,
                        onValueChange = { fileSizeText = it },
                        label = { Text("File / Dataset Size ($sizeUnitLabel)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("transfer_size_input")
                    )
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MB" to 1e6, "GB" to 1e9, "TB" to 1e12, "MiB" to 1048576.0, "GiB" to 1073741824.0).forEach { (lbl, fac) ->
                            FilterChip(
                                selected = sizeUnitLabel == lbl,
                                onClick = { sizeUnitLabel = lbl; sizeUnitFactor = fac },
                                label = { Text(lbl, fontFamily = JetBrainsMonoFontFamily) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = linkMbpsText,
                        onValueChange = { linkMbpsText = it },
                        label = { Text("Link Bandwidth (Mbps)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("transfer_bw_input")
                    )
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("100M" to "100", "1G" to "1000", "2.5G" to "2500", "10G" to "10000", "40G" to "40000").forEach { (lbl, v) ->
                            AssistChip(onClick = { linkMbpsText = v }, label = { Text(lbl, fontFamily = JetBrainsMonoFontFamily) })
                        }
                    }
                    Text("Protocol Overhead: ${overheadPct.roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = overheadPct, onValueChange = { overheadPct = it }, valueRange = 0f..35f, steps = 34)
                    OutlinedTextField(
                        value = rttMsText,
                        onValueChange = { rttMsText = it },
                        label = { Text("Round-Trip Latency RTT (ms)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("transfer_result_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        transfer.formattedDuration,
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    LinkKvRow("Effective Goodput", "${String.format("%.2f", transfer.throughputMBps)} MB/s")
                    LinkKvRow("Required TCP Window (BDP)", "${String.format("%.1f", bdpKb)} KB (${String.format("%.2f", bdpKb / 1024.0)} MB)")
                    LinkKvRow("Min RFC 7323 Scale Shift", "${max(0, CseNetworkingEngine.ceilLog2((bdpKb * 1024.0) / 65535.0))}")
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = freqGhzText, onValueChange = { freqGhzText = it }, label = { Text("Freq (GHz)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = distKmText, onValueChange = { distKmText = it }, label = { Text("Dist (km)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = txDbmText, onValueChange = { txDbmText = it }, label = { Text("Tx (dBm)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = txGainText, onValueChange = { txGainText = it }, label = { Text("Tx Gain (dBi)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = rxGainText, onValueChange = { rxGainText = it }, label = { Text("Rx Gain (dBi)") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = rxSensDbmText, onValueChange = { rxSensDbmText = it }, label = { Text("Rx Sens (dBm)") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("rf_link_result_card")
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${String.format("%.1f", linkBudget.rxPowerDbm)} dBm",
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (linkBudget.fadeMarginDb >= 6.0) labColors.logicHigh else labColors.warningColor
                        )
                        Text(linkBudget.statusLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                    }
                    LinkKvRow("Free-Space Path Loss (FSPL)", "${String.format("%.2f", linkBudget.fsplDb)} dB")
                    LinkKvRow("EIRP (incl. 3 dB cable loss)", "${String.format("%.2f", linkBudget.eirpDbm)} dBm")
                    LinkKvRow("Fade Margin", "${String.format("%.2f", linkBudget.fadeMarginDb)} dB")

                    // Rx Power vs Distance Chart
                    val primaryCurve = MaterialTheme.colorScheme.primary
                    val sensColor = MaterialTheme.colorScheme.error
                    val gridColor = MaterialTheme.colorScheme.outlineVariant
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .padding(top = 6.dp)
                    ) {
                        val pts = linkBudget.distanceCurve
                        if (pts.size < 2) return@Canvas
                        val minX = pts.first().first
                        val maxX = pts.last().first
                        val minY = minOf(rxSens - 12.0, pts.minOf { it.second } - 4.0)
                        val maxY = maxOf(rxSens + 12.0, pts.maxOf { it.second } + 4.0)
                        val yRange = (maxY - minY).coerceAtLeast(1.0)
                        val xRange = (maxX - minX).coerceAtLeast(0.01)

                        for (i in 0..3) {
                            val gy = size.height * i / 3f
                            drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
                        }
                        val sensY = (size.height * (1.0 - (rxSens - minY) / yRange)).toFloat()
                        drawLine(
                            color = sensColor,
                            start = Offset(0f, sensY),
                            end = Offset(size.width, sensY),
                            strokeWidth = 2f,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                        )
                        val path = Path()
                        pts.forEachIndexed { i, (dk, rx) ->
                            val x = ((dk - minX) / xRange * size.width).toFloat()
                            val y = (size.height * (1.0 - (rx - minY) / yRange)).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, color = primaryCurve, style = Stroke(width = 3.2f, cap = StrokeCap.Round))
                    }
                    Text(
                        "Solid: Rx Power (dBm) vs Distance (0.02–${String.format("%.1f", linkBudget.distanceCurve.last().first)} km)  •  Dashed: Rx Sensitivity ($rxSens dBm)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LinkKvRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.SemiBold)
    }
}
