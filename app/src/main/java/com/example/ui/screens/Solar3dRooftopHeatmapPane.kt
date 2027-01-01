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

@Composable
fun Solar3dRooftopHeatmapPane(
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var tiltAngle by remember { mutableStateOf("12.0") }
    var azimuthAngle by remember { mutableStateOf("180.0") }
    var rowPitchM by remember { mutableStateOf("2.4") }
    var roofAreaM2 by remember { mutableStateOf("2500.0") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("solar_3d_rooftop_heatmap_pane"),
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
                    Icon(Icons.Default.ViewInAr, contentDescription = null, tint = labColors.warningColor)
                    Column {
                        Text("Interactive 3D Rooftop Solar Layout & Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Inter-Row Pitch, Shading Loss Heatmap & Albedo Optimization", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Inputs
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Rooftop Geometry & Tilt Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tiltAngle,
                        onValueChange = { tiltAngle = it },
                        label = { Text("Tilt Angle (°)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("roof_tilt_input")
                    )
                    OutlinedTextField(
                        value = azimuthAngle,
                        onValueChange = { azimuthAngle = it },
                        label = { Text("Azimuth (°)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("roof_azimuth_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rowPitchM,
                        onValueChange = { rowPitchM = it },
                        label = { Text("Row Pitch (m)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = roofAreaM2,
                        onValueChange = { roofAreaM2 = it },
                        label = { Text("Roof Area (m²)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Heatmap Results KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("roof_heatmap_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Shading Heatmap & Yield Analysis", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.warningColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Estimated Capacity", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("450 kWp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Inter-Row Shade Loss", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("1.4%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Performance Ratio (PR)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("84.5%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
            }
        }
    }
}
