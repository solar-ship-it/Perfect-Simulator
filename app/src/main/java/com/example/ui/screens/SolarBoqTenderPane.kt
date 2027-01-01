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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.storage.NetMeteringApplicationMeta
import com.example.data.storage.NetMeteringApprovalPdfExporter
import com.example.domain.calculators.BoqTenderPricingEngine
import com.example.domain.calculators.TenderBoqInput
import com.example.domain.model.AppCurrency
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

@Composable
fun SolarBoqTenderPane(
    currency: AppCurrency = AppCurrency.BDT,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val labColors = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    var capacityText by remember { mutableStateOf("1000.0") }
    var inverterKwText by remember { mutableStateOf("800.0") }
    var txKvaText by remember { mutableStateOf("1000.0") }
    var battKwhText by remember { mutableStateOf("400.0") }
    var includeBatt by remember { mutableStateOf(true) }
    var panelWattText by remember { mutableStateOf("580.0") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val input = remember(capacityText, inverterKwText, txKvaText, battKwhText, includeBatt, panelWattText) {
        TenderBoqInput(
            systemCapacityKwp = capacityText.toDoubleOrNull() ?: 1000.0,
            inverterCapacityKw = inverterKwText.toDoubleOrNull() ?: 800.0,
            transformerKva = txKvaText.toDoubleOrNull() ?: 1000.0,
            batteryStorageKwh = battKwhText.toDoubleOrNull() ?: 400.0,
            includeBattery = includeBatt,
            panelWatt = panelWattText.toDoubleOrNull() ?: 580.0
        )
    }

    val result = remember(input) { BoqTenderPricingEngine.generate(input) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("solar_boq_tender_pane"),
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
                    Icon(Icons.Default.RequestQuote, contentDescription = null, tint = labColors.warningColor)
                    Column {
                        Text("Automated Tender BOQ & Cost Estimator", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Itemized Equipment, VAT, Contingency & Net-Metering Approval PDF", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }

        // Action Buttons: Share Net-Metering PDF
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    val meta = NetMeteringApplicationMeta(
                        solarCapacityKwp = input.systemCapacityKwp,
                        transformerCapacityKva = input.transformerKva
                    )
                    NetMeteringApprovalPdfExporter.sharePdf(context, meta)
                    statusMsg = "Generated & shared BPDB/DESCO Net-Metering Application PDF."
                },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("tender_export_net_metering_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export Net-Metering Application PDF", maxLines = 1)
            }
        }

        // Inputs Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Project Capacity & Sizing Parameters", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = capacityText,
                        onValueChange = { capacityText = it },
                        label = { Text("Solar Capacity (kWp)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_capacity_input")
                    )
                    OutlinedTextField(
                        value = inverterKwText,
                        onValueChange = { inverterKwText = it },
                        label = { Text("Inverter (kW)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_inverter_input")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = txKvaText,
                        onValueChange = { txKvaText = it },
                        label = { Text("Transformer (kVA)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_tx_input")
                    )
                    OutlinedTextField(
                        value = panelWattText,
                        onValueChange = { panelWattText = it },
                        label = { Text("Module Watt (W)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("tender_panel_watt_input")
                    )
                }
            }
        }

        // Summary KPI Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, labColors.warningColor.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth().testTag("tender_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Turnkey Tender Financial Summary", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = labColors.warningColor)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Grand Total (${currency.code})", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%,.0f", result.grandTotalBdt)} BDT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Unit Cost / Wp", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("${String.format(java.util.Locale.US, "%.2f", result.costPerWattBdt)} BDT/Wp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.logicHigh, fontFamily = JetBrainsMonoFontFamily)
                    }
                    Column {
                        Text("Approx. USD", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        Text("\$${String.format(java.util.Locale.US, "%.2f", result.costPerWpUsd)} /Wp", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = labColors.voltagePositive, fontFamily = JetBrainsMonoFontFamily)
                    }
                }
            }
        }

        // Itemized Line Table
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Itemized Bill of Quantities (BOQ)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                result.items.forEach { item ->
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
                                Text(item.description, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("${item.category} • Qty: ${String.format(java.util.Locale.US, "%,.0f", item.qty)} ${item.unit}", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Text("${String.format(java.util.Locale.US, "%,.0f", item.totalBdt)} BDT", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, fontFamily = JetBrainsMonoFontFamily, color = cs.primary)
                        }
                    }
                }
            }
        }

        statusMsg?.let { msg ->
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = labColors.logicHigh.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.labelMedium, color = labColors.logicHigh)
            }
        }
    }
}
