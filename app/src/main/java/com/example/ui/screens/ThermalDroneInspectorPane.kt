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
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

data class ThermalAnomaly(
    val stringId: String,
    val defectType: String,
    val maxTempC: Double,
    val deltaTC: Double,
    val severity: String,
    val action: String
)

@Composable
fun ThermalDroneInspectorPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var anomalies by remember {
        mutableStateOf(
            listOf(
                ThermalAnomaly("STRING-04", "Bypass Diode Short", 78.5, 32.0, "CRITICAL", "Replace junction box diode and inspect bypass leads."),
                ThermalAnomaly("STRING-12", "Single Cell Hotspot", 68.0, 21.5, "MAJOR", "Check for micro-crack or localized shading leaf debris."),
                ThermalAnomaly("STRING-19", "DC Connector High Resistance", 82.0, 35.5, "CRITICAL", "Recrimp MC4 connector pair immediately to prevent fire hazard.")
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("thermal_drone_inspector_pane"),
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
                    Icon(Icons.Default.Thermostat, contentDescription = null, tint = cs.error)
                    Column {
                        Text("Thermal Drone Inspection & Thermography Analyzer", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Infrared Hotspot Detection, Delta-T Analysis & Corrective Action", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Summary KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.error.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("thermal_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Thermography Scan Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = cs.error)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Anomalies", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${anomalies.size} Hotspots", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Max Core Temp", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("82.0 °C", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = cs.error, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Max Delta-T", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("+35.5 ΔT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.warningColor, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
            }
        }

        // Anomaly List
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            anomalies.forEach { a ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, if (a.severity == "CRITICAL") cs.error else labColors.warningColor),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${a.stringId} • ${a.defectType}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text("${a.maxTempC} °C (+${a.deltaTC} ΔT)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = cs.error, fontFamily = JetBrainsMonoFontFamily)
                        }
                        Text("Recommended Action: ${a.action}", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
