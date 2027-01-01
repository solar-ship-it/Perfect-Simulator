package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.calculators.ScadaTelemetryEngine
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.delay

@Composable
fun ScadaTelemetryLabPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var tick by remember { mutableIntStateOf(0) }
    var vcbClosed by remember { mutableStateOf(true) }
    var pollingActive by remember { mutableStateOf(true) }

    LaunchedEffect(pollingActive) {
        while (pollingActive) {
            delay(1500)
            tick++
        }
    }

    val state = remember(tick, vcbClosed) { ScadaTelemetryEngine.pollState(tick, vcbClosed) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("scada_telemetry_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Dns, contentDescription = null, tint = labColors.voltagePositive)
                    Column {
                        Text("IEC 61850 & Modbus TCP SCADA Telemetry", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Substation Automation, Real-Time Polling & Remote Breaker Control", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Control Panel
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("11kV VCB Remote Control", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(if (vcbClosed) "Breaker Status: CLOSED (Energized)" else "Breaker Status: OPEN (Tripped)", style = MaterialTheme.typography.labelSmall, color = if (vcbClosed) labColors.logicHigh else cs.error)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vcbClosed = !vcbClosed },
                        colors = ButtonDefaults.buttonColors(containerColor = if (vcbClosed) cs.error else labColors.logicHigh),
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("scada_toggle_vcb_btn")
                    ) {
                        Text(if (vcbClosed) "Trip VCB" else "Close VCB")
                    }
                }
            }
        }

        // Live Telemetry KPI Cards
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("TX Temp", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("${String.format(java.util.Locale.US, "%.1f", state.transformerTempC)} °C", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Bus Voltage", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("${String.format(java.util.Locale.US, "%.1f", state.busVoltageV)} V", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = labColors.voltagePositive)
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.weight(1f)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Active Power", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text("${String.format(java.util.Locale.US, "%.1f", state.activePowerKw)} kW", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = labColors.logicHigh)
                }
            }
        }

        // Modbus Holding Registers Table
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Modbus TCP Holding Registers (Function Code 03)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                state.holdingRegisters.forEach { reg ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("[${reg.address}] ${reg.name}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                                Text(reg.description, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Text("${String.format(java.util.Locale.US, "%.2f", reg.value)} ${reg.unit}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = cs.primary)
                        }
                    }
                }
            }
        }
    }
}
