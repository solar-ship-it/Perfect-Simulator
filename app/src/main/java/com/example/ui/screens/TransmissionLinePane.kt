package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.data.storage.LabChartSeries
import com.example.data.storage.LabReportExporter
import com.example.domain.calculators.*
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors

private const val TX_LINE_LAB_KEY = "tx_line_match_lab"

@Composable
fun TransmissionLinePane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: ((List<Pair<String, String>>, String, String, List<LabChartSeries>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val context = LocalContext.current
    var exportStatus by remember { mutableStateOf<String?>(null) }
    val customPresets = remember(savedPresets) { savedPresets.filter { it.labKey == TX_LINE_LAB_KEY } }
    var showSaveDialog by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    var selectedPresetId by rememberSaveable { mutableStateOf("rg58_2400") }
    var modeName by rememberSaveable { mutableStateOf(TxLineMode.TERMINATED_LINE.name) }
    var topologyName by rememberSaveable { mutableStateOf(TxMatchTopology.L_NETWORK.name) }
    var selectedMatchIndex by rememberSaveable { mutableStateOf(0) }
    var geometryName by rememberSaveable { mutableStateOf(TxGeometryType.COAXIAL.name) }

    // Common RF inputs
    var z0Text by rememberSaveable { mutableStateOf("50") }
    var freqMhzText by rememberSaveable { mutableStateOf("2400") }
    var lengthMmText by rememberSaveable { mutableStateOf("120") }
    var vfText by rememberSaveable { mutableStateOf("0.66") }
    var attenText by rememberSaveable { mutableStateOf("80") }

    // Source & Load complex impedance inputs
    var rsText by rememberSaveable { mutableStateOf("50") }
    var xsText by rememberSaveable { mutableStateOf("0") }
    var rlText by rememberSaveable { mutableStateOf("75") }
    var xlText by rememberSaveable { mutableStateOf("35") }

    // Physical Geometry inputs
    var erText by rememberSaveable { mutableStateOf("2.25") }
    var dimAText by rememberSaveable { mutableStateOf("0.9") }   // Coax d / Microstrip W / Twin-Lead d
    var dimBText by rememberSaveable { mutableStateOf("2.95") }  // Coax D / Microstrip H / Twin-Lead S
    var thicknessText by rememberSaveable { mutableStateOf("0.035") }

    val mode = TxLineMode.entries.firstOrNull { it.name == modeName } ?: TxLineMode.TERMINATED_LINE
    val topology = TxMatchTopology.entries.firstOrNull { it.name == topologyName } ?: TxMatchTopology.L_NETWORK
    val geometry = TxGeometryType.entries.firstOrNull { it.name == geometryName } ?: TxGeometryType.COAXIAL

    val z0 = (z0Text.toDoubleOrNull() ?: 50.0).coerceIn(1.0, 2000.0)
    val freqHz = ((freqMhzText.toDoubleOrNull() ?: 1000.0).coerceIn(0.001, 500_000.0)) * 1e6
    val lengthM = ((lengthMmText.toDoubleOrNull() ?: 100.0).coerceIn(0.0, 1_000_000.0)) / 1000.0
    val vf = (vfText.toDoubleOrNull() ?: 0.66).coerceIn(0.1, 1.0)
    val atten = (attenText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 5000.0)

    val sourceZ = RfComplex((rsText.toDoubleOrNull() ?: 50.0).coerceIn(0.1, 50_000.0), xsText.toDoubleOrNull() ?: 0.0)
    val loadZ = RfComplex((rlText.toDoubleOrNull() ?: 50.0).coerceIn(0.1, 50_000.0), xlText.toDoubleOrNull() ?: 0.0)

    val er = (erText.toDoubleOrNull() ?: 2.25).coerceIn(1.0, 20.0)
    val dimA = (dimAText.toDoubleOrNull() ?: 0.9).coerceIn(0.01, 500.0)
    val dimB = (dimBText.toDoubleOrNull() ?: 2.95).coerceIn(0.02, 500.0)
    val thickness = (thicknessText.toDoubleOrNull() ?: 0.035).coerceIn(0.0, 5.0)

    val lineResult = remember(z0, freqHz, lengthM, vf, atten, loadZ) {
        TransmissionLineEngine.analyzeLine(z0, freqHz, lengthM, vf, atten, loadZ)
    }

    val matchSolutions = remember(topology, freqHz, z0, vf, sourceZ, loadZ) {
        TransmissionLineEngine.synthesizeMatch(topology, freqHz, z0, vf, sourceZ, loadZ)
    }

    val activeMatch = matchSolutions.getOrNull(selectedMatchIndex.coerceIn(0, (matchSolutions.size - 1).coerceAtLeast(0)))

    val geomResult = remember(geometry, freqHz, er, dimA, dimB, thickness) {
        TransmissionLineEngine.calculateGeometry(geometry, freqHz, er, dimA, dimB, thickness)
    }

    LaunchedEffect(onReportSnapshot, mode, lineResult, activeMatch, geomResult, z0, freqHz, lengthM, vf, atten) {
        if (onReportSnapshot == null) return@LaunchedEffect
        val rows = mutableListOf<Pair<String, String>>(
            "Mode" to mode.shortLabel,
            "Frequency" to TxLineFormatter.frequency(freqHz),
            "Z0" to "${TxLineFormatter.num(z0, 2)} Ω"
        )
        val chartSeries = mutableListOf<LabChartSeries>()
        var formula = "Γ = (ZL - Z0)/(ZL + Z0) | VSWR = (1+|Γ|)/(1-|Γ|) | RL = -20·log10(|Γ|)"
        var chartTitle = "S-Parameter Response (dB)"
        when (mode) {
            TxLineMode.TERMINATED_LINE -> {
                rows.add("Load ZL" to loadZ.format(2))
                rows.add("Line Length" to "${TxLineFormatter.num(lengthM * 1000.0, 2)} mm (${TxLineFormatter.num(lineResult.electricalLengthLambda, 3)}λ)")
                rows.add("VSWR" to "${TxLineFormatter.num(lineResult.vswr, 2)}:1")
                rows.add("Return Loss" to "${TxLineFormatter.num(lineResult.returnLossDb, 1)} dB")
                rows.add("Input Z (Zin)" to lineResult.inputZ.format(2))
                rows.add("Reflected Power" to "${TxLineFormatter.num(lineResult.reflectedPowerPct, 1)}%")
                val sweep = TransmissionLineEngine.sweepSParametersForLine(z0, freqHz, lengthM, vf, atten, z0)
                chartSeries.add(
                    LabChartSeries(
                        "|S21| dB",
                        android.graphics.Color.rgb(37, 99, 235),
                        sweep.map { (it.freqHz / 1e6) to (20.0 * kotlin.math.log10(it.s21.mag().coerceAtLeast(1e-4))) }
                    )
                )
            }
            TxLineMode.IMPEDANCE_MATCH -> {
                rows.add("Source ZS" to sourceZ.format(2))
                rows.add("Load ZL" to loadZ.format(2))
                activeMatch?.let { sol ->
                    rows.add("Network" to sol.title)
                    rows.add("Residual VSWR" to "${TxLineFormatter.num(sol.residualVswr, 2)}:1")
                    rows.add("Q Factor" to TxLineFormatter.num(sol.qFactor, 2))
                    rows.add("Matched Zin" to sol.matchedZin.format(2))
                    val sweep = TransmissionLineEngine.sweepSParametersForMatch(sol, freqHz, sourceZ.re.coerceAtLeast(1.0), vf)
                    chartSeries.add(
                        LabChartSeries(
                            "|S11| dB",
                            android.graphics.Color.rgb(220, 38, 38),
                            sweep.map { (it.freqHz / 1e6) to (20.0 * kotlin.math.log10(it.s11.mag().coerceAtLeast(1e-4))) }
                        )
                    )
                    chartSeries.add(
                        LabChartSeries(
                            "|S21| dB",
                            android.graphics.Color.rgb(22, 163, 74),
                            sweep.map { (it.freqHz / 1e6) to (20.0 * kotlin.math.log10(it.s21.mag().coerceAtLeast(1e-4))) }
                        )
                    )
                }
            }
            TxLineMode.LINE_GEOMETRY -> {
                formula = geomResult.formulaSummary
                chartTitle = "Geometry Parameters"
                rows.add("Geometry" to geometry.label)
                rows.add("Dielectric εr" to TxLineFormatter.num(er, 2))
                rows.add("Calculated Z0" to "${TxLineFormatter.num(geomResult.z0Ohm, 2)} Ω")
                rows.add("Velocity Factor" to TxLineFormatter.num(geomResult.velocityFactor, 3))
                rows.add("C / m" to "${TxLineFormatter.num(geomResult.capacitancePfPerM, 1)} pF/m")
                rows.add("L / m" to "${TxLineFormatter.num(geomResult.inductanceNhPerM, 1)} nH/m")
            }
        }
        onReportSnapshot(rows, formula, chartTitle, chartSeries)
    }

    fun applyPreset(preset: TxLinePreset) {
        selectedPresetId = preset.id
        modeName = preset.mode.name
        topologyName = preset.topology.name
        selectedMatchIndex = 0
        z0Text = TxLineFormatter.input(preset.z0Ohm)
        freqMhzText = TxLineFormatter.input(preset.freqMhz)
        lengthMmText = TxLineFormatter.input(preset.lengthMm)
        vfText = TxLineFormatter.input(preset.velocityFactor)
        attenText = TxLineFormatter.input(preset.attenuationDbPer100m)
        rsText = TxLineFormatter.input(preset.rsOhm)
        xsText = TxLineFormatter.input(preset.xsOhm)
        rlText = TxLineFormatter.input(preset.rlOhm)
        xlText = TxLineFormatter.input(preset.xlOhm)
        if (preset.id == "fr4_microstrip") {
            geometryName = TxGeometryType.MICROSTRIP.name
            erText = "4.4"
            dimAText = "3.0"
            dimBText = "1.6"
            thicknessText = "0.035"
        }
    }

    val statusColor = when (mode) {
        TxLineMode.TERMINATED_LINE -> when {
            lineResult.vswr < 1.5 -> labColors.logicHigh
            lineResult.vswr < 2.5 -> labColors.warningColor
            else -> MaterialTheme.colorScheme.error
        }
        TxLineMode.IMPEDANCE_MATCH -> if ((activeMatch?.residualVswr ?: 99.0) < 1.25) labColors.logicHigh else labColors.warningColor
        TxLineMode.LINE_GEOMETRY -> MaterialTheme.colorScheme.primary
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .testTag("tx_line_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Presets Strip
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RF & Transmission Line Presets",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                IconButton(
                    onClick = {
                        saveName = "${mode.shortLabel} ${freqMhzText}MHz"
                        showSaveDialog = true
                    },
                    modifier = Modifier.minimumInteractiveComponentSize().testTag("tx_save_preset_btn")
                ) {
                    Icon(
                        Icons.Default.BookmarkAdd,
                        contentDescription = "Save custom transmission line preset",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TransmissionLineEngine.presets.forEach { preset ->
                    FilterChip(
                        selected = selectedPresetId == preset.id,
                        onClick = { applyPreset(preset) },
                        label = { Text(preset.name, maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("tx_preset_${preset.id}")
                    )
                }
            }
            if (customPresets.isNotEmpty()) {
                Text("Saved Custom Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customPresets.forEach { preset ->
                        SavedPresetChipRow(
                            preset = preset,
                            onApply = {
                                val parts = preset.data.split('|')
                                if (parts.size >= 16) {
                                    selectedPresetId = preset.id
                                    modeName = parts[0]
                                    topologyName = parts[1]
                                    geometryName = parts[2]
                                    z0Text = parts[3]
                                    freqMhzText = parts[4]
                                    lengthMmText = parts[5]
                                    vfText = parts[6]
                                    attenText = parts[7]
                                    rsText = parts[8]
                                    xsText = parts[9]
                                    rlText = parts[10]
                                    xlText = parts[11]
                                    erText = parts[12]
                                    dimAText = parts[13]
                                    dimBText = parts[14]
                                    thicknessText = parts[15]
                                    selectedMatchIndex = 0
                                }
                            },
                            onDelete = { onDeletePreset(preset.id) }
                        )
                    }
                }
            }
        }

        // 2. Mode Switcher (Segmented Buttons)
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            TxLineMode.entries.forEachIndexed { idx, m ->
                SegmentedButton(
                    selected = mode == m,
                    onClick = { modeName = m.name },
                    shape = SegmentedButtonDefaults.itemShape(idx, TxLineMode.entries.size),
                    modifier = Modifier.testTag("tx_mode_${m.name.lowercase()}")
                ) {
                    Text(m.shortLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 3. Hero Telemetry Summary Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = statusColor.copy(alpha = 0.10f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.50f)),
            modifier = Modifier.fillMaxWidth().testTag("tx_summary_card")
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (mode) {
                    TxLineMode.TERMINATED_LINE -> {
                        val badgeLabel = when {
                            lineResult.vswr < 1.5 -> "EXCELLENT MATCH"
                            lineResult.vswr < 2.5 -> "MODERATE VSWR"
                            else -> "HIGH MISMATCH"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "Z0 = ${TxLineFormatter.num(lineResult.z0Ohm, 1)} Ω @ ${TxLineFormatter.frequency(lineResult.freqHz)} • $badgeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "VSWR ${TxLineFormatter.num(lineResult.vswr, 2)}:1  •  RL ${TxLineFormatter.num(lineResult.returnLossDb, 1)} dB",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    modifier = Modifier.testTag("tx_primary_result_text")
                                )
                            }
                            CopyIconButton(
                                textToCopy = "Tx Line Z0=${TxLineFormatter.num(lineResult.z0Ohm, 1)}Ω @ ${TxLineFormatter.frequency(lineResult.freqHz)}: VSWR=${TxLineFormatter.num(lineResult.vswr, 2)}:1, RL=${TxLineFormatter.num(lineResult.returnLossDb, 1)} dB, Zin=${lineResult.inputZ.format(2)}",
                                contentDescription = "Copy transmission line summary",
                                testTag = "copy_tx_result_btn"
                            )
                        }
                        Text(
                            text = "Zin = ${lineResult.inputZ.format(2)}  •  ΓL = ${TxLineFormatter.num(lineResult.gammaLoad.mag(), 3)} ∠ ${TxLineFormatter.num(lineResult.gammaLoad.angleDeg(), 1)}°",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TxMetricTile("Elec. Length", "${TxLineFormatter.num(lineResult.electricalLengthLambda, 3)}λ (${TxLineFormatter.num(lineResult.electricalLengthDeg, 1)}°)", Modifier.weight(1f))
                            TxMetricTile("Refl. / Loss", "${TxLineFormatter.num(lineResult.reflectedPowerPct, 1)}% / ${TxLineFormatter.num(lineResult.totalLineLossDb, 2)}dB", Modifier.weight(1f))
                            TxMetricTile("Delay / λ", "${TxLineFormatter.num(lineResult.propagationDelayNs, 2)}ns / ${TxLineFormatter.lengthMm(lineResult.wavelengthM * 1000.0)}", Modifier.weight(1f))
                        }
                    }

                    TxLineMode.IMPEDANCE_MATCH -> {
                        val sol = activeMatch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${topology.label.uppercase()} • ${sourceZ.format(1)} → ${loadZ.format(1)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (sol != null) "VSWR ${TxLineFormatter.num(sol.residualVswr, 2)}:1  •  Q = ${TxLineFormatter.num(sol.qFactor, 2)}" else "No Realizable Match",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    modifier = Modifier.testTag("tx_primary_result_text")
                                )
                            }
                            if (sol != null) {
                                CopyIconButton(
                                    textToCopy = "${topology.label} ${sourceZ.format(1)}→${loadZ.format(1)}: VSWR=${TxLineFormatter.num(sol.residualVswr, 2)}:1, Q=${TxLineFormatter.num(sol.qFactor, 2)}, Zin=${sol.matchedZin.format(2)}",
                                    contentDescription = "Copy impedance match summary",
                                    testTag = "copy_tx_result_btn"
                                )
                            }
                        }
                        if (sol != null) {
                            Text(
                                text = "Zin = ${sol.matchedZin.format(2)}  •  Est. BW ≈ ${TxLineFormatter.frequency(sol.estBandwidthHz)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TxMetricTile("Topology", sol.subtitle, Modifier.weight(1.3f))
                                TxMetricTile("Return Loss", "${TxLineFormatter.num(sol.returnLossDb.coerceAtMost(99.9), 1)} dB", Modifier.weight(0.7f))
                            }
                        }
                    }

                    TxLineMode.LINE_GEOMETRY -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${geometry.label.uppercase()} • ${geomResult.formulaSummary}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Z0 = ${TxLineFormatter.num(geomResult.z0Ohm, 2)} Ω  •  VF = ${TxLineFormatter.num(geomResult.velocityFactor, 3)}",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    modifier = Modifier.testTag("tx_primary_result_text")
                                )
                            }
                            CopyIconButton(
                                textToCopy = "${geometry.label}: Z0=${TxLineFormatter.num(geomResult.z0Ohm, 2)} Ω, VF=${TxLineFormatter.num(geomResult.velocityFactor, 3)}, C=${TxLineFormatter.num(geomResult.capacitancePfPerM, 1)} pF/m, L=${TxLineFormatter.num(geomResult.inductanceNhPerM, 1)} nH/m",
                                contentDescription = "Copy line geometry summary",
                                testTag = "copy_tx_result_btn"
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TxMetricTile("C / m", "${TxLineFormatter.num(geomResult.capacitancePfPerM, 1)} pF/m", Modifier.weight(1f))
                            TxMetricTile("L / m", "${TxLineFormatter.num(geomResult.inductanceNhPerM, 1)} nH/m", Modifier.weight(1f))
                            TxMetricTile("Delay / m", "${TxLineFormatter.num(geomResult.propagationDelayNsPerM, 2)} ns/m", Modifier.weight(1f))
                        }
                    }
                }

                if (mode == TxLineMode.TERMINATED_LINE || mode == TxLineMode.IMPEDANCE_MATCH) {
                    val canExportMatch = mode == TxLineMode.TERMINATED_LINE || activeMatch != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = exportStatus ?: "51-pt broadband Touchstone 1.0",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = {
                                val (title, refZ, points) = if (mode == TxLineMode.TERMINATED_LINE) {
                                    Triple(
                                        "TxLine ${TxLineFormatter.num(z0, 1)}Ohm ${TxLineFormatter.num(lengthM * 1000.0, 1)}mm",
                                        z0,
                                        TransmissionLineEngine.sweepSParametersForLine(z0, freqHz, lengthM, vf, atten, z0)
                                    )
                                } else {
                                    val sol = activeMatch ?: return@FilledTonalButton
                                    Triple(
                                        "${sol.topology.label} ${sol.title}",
                                        sourceZ.re.coerceAtLeast(1.0),
                                        TransmissionLineEngine.sweepSParametersForMatch(sol, freqHz, sourceZ.re.coerceAtLeast(1.0), vf)
                                    )
                                }
                                val s2p = TransmissionLineEngine.formatTouchstoneS2p(title, refZ, points)
                                val base = if (mode == TxLineMode.TERMINATED_LINE) "txline_sweep" else "match_network"
                                LabReportExporter.writeAndShareTouchstoneS2p(context, base, title, s2p)
                                    .onSuccess { file -> exportStatus = "Exported ${file.name}" }
                                    .onFailure { err -> exportStatus = "Export failed: ${err.message ?: "error"}" }
                            },
                            enabled = canExportMatch,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("tx_export_s2p_btn")
                        ) {
                            Icon(Icons.Default.FileDownload, contentDescription = "Export Touchstone S2P", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Export .s2p", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }

        // 4. Mode-specific Interactive Visual Charts
        if (mode == TxLineMode.TERMINATED_LINE || mode == TxLineMode.IMPEDANCE_MATCH) {
            val chartTitle = if (mode == TxLineMode.TERMINATED_LINE) "Smith Chart (Load → Input)" else "Smith Chart (Matching Path)"
            val traj = if (mode == TxLineMode.TERMINATED_LINE) lineResult.smithArcPoints else (activeMatch?.smithPath ?: emptyList())
            val startG = traj.firstOrNull() ?: lineResult.gammaLoad
            val endG = traj.lastOrNull() ?: lineResult.gammaInput
            val normLabel = if (mode == TxLineMode.TERMINATED_LINE) "Z0=${TxLineFormatter.compact(z0)}Ω" else "RS=${TxLineFormatter.compact(sourceZ.re)}Ω"

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(chartTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            TxLegendDot(labColors.warningColor, "ZL")
                            TxLegendDot(labColors.logicHigh, if (mode == TxLineMode.TERMINATED_LINE) "Zin" else "Match")
                        }
                    }
                    SmithChartCanvas(
                        trajectory = traj,
                        startGamma = startG,
                        endGamma = endG,
                        vswrRadius = lineResult.gammaLoad.mag().toFloat(),
                        z0Label = normLabel,
                        gridColor = MaterialTheme.colorScheme.outlineVariant,
                        accentColor = labColors.currentFlow,
                        startColor = labColors.warningColor,
                        endColor = labColors.logicHigh,
                        surfaceColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        showVswrCircle = mode == TxLineMode.TERMINATED_LINE,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(256.dp)
                            .testTag("tx_smith_chart_canvas")
                    )
                }
            }
        }

        when (mode) {
            TxLineMode.TERMINATED_LINE -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Standing Wave Envelope", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                TxLegendDot(labColors.voltagePositive, "|V(z)|")
                                TxLegendDot(labColors.currentFlow, "|I(z)|")
                            }
                        }
                        StandingWaveCanvas(
                            samples = lineResult.standingWave,
                            voltageColor = labColors.voltagePositive,
                            currentColor = labColors.currentFlow,
                            gridColor = MaterialTheme.colorScheme.outlineVariant,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(128.dp).testTag("tx_standing_wave_canvas")
                        )
                    }
                }
            }

            TxLineMode.IMPEDANCE_MATCH -> {
                // Topology chips
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TxMatchTopology.entries.forEach { topo ->
                        FilterChip(
                            selected = topology == topo,
                            onClick = {
                                topologyName = topo.name
                                selectedMatchIndex = 0
                            },
                            label = { Text(topo.shortLabel, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("tx_match_topo_${topo.name.lowercase()}")
                        )
                    }
                }

                // Synthesized Network Diagram & Solutions List
                activeMatch?.let { sol ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(sol.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            MatchingNetworkDiagramCanvas(
                                solution = sol,
                                wireColor = MaterialTheme.colorScheme.onSurface,
                                elementColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                accentColor = labColors.currentFlow,
                                modifier = Modifier.fillMaxWidth().height(112.dp).testTag("tx_match_diagram_canvas")
                            )
                            Text(
                                text = sol.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            sol.elements.forEach { elem ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${elem.label} (${if (elem.placement == MatchElementKind.QUARTER_WAVE_LINE) "Line" else "X=${TxLineFormatter.num(elem.reactanceOhm, 1)}Ω"})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = elem.componentValueText,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        color = labColors.voltagePositive
                                    )
                                }
                            }
                        }
                    }

                    if (matchSolutions.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Alternative Solutions (${matchSolutions.size})", style = MaterialTheme.typography.labelLarge)
                            matchSolutions.forEachIndexed { idx, candidate ->
                                val isSelected = idx == selectedMatchIndex
                                Surface(
                                    onClick = { selectedMatchIndex = idx },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        if (isSelected) 1.5.dp else 1.dp,
                                        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                                    ),
                                    modifier = Modifier.fillMaxWidth().testTag("tx_match_sol_$idx")
                                ) {
                                    Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(candidate.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(candidate.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = JetBrainsMonoFontFamily)
                                        }
                                        Text(
                                            "Q=${TxLineFormatter.num(candidate.qFactor, 1)}",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = labColors.currentFlow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TxLineMode.LINE_GEOMETRY -> {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TxGeometryType.entries.forEach { g ->
                        FilterChip(
                            selected = geometry == g,
                            onClick = {
                                geometryName = g.name
                                when (g) {
                                    TxGeometryType.COAXIAL -> {
                                        erText = "2.25"; dimAText = "0.9"; dimBText = "2.95"
                                    }
                                    TxGeometryType.MICROSTRIP -> {
                                        erText = "4.4"; dimAText = "3.0"; dimBText = "1.6"; thicknessText = "0.035"
                                    }
                                    TxGeometryType.TWIN_LEAD -> {
                                        erText = "1.0"; dimAText = "1.0"; dimBText = "6.13"
                                    }
                                }
                            },
                            label = { Text(g.label, maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("tx_geom_${g.name.lowercase()}")
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${geometry.label} Cross-Section", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        TxGeometryCrossSectionCanvas(
                            geometry = geometry,
                            result = geomResult,
                            conductorColor = labColors.warningColor,
                            dielectricColor = labColors.currentFlow,
                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth().height(124.dp).testTag("tx_geom_canvas")
                        )
                        Button(
                            onClick = {
                                z0Text = TxLineFormatter.num(geomResult.z0Ohm, 2)
                                vfText = TxLineFormatter.num(geomResult.velocityFactor, 3)
                                modeName = TxLineMode.TERMINATED_LINE.name
                            },
                            modifier = Modifier.fillMaxWidth().testTag("tx_apply_geom_z0_btn")
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Apply Z0 (${TxLineFormatter.num(geomResult.z0Ohm, 1)}Ω) & VF to Tx Line")
                        }
                    }
                }
            }
        }

        // 5. Parameter Inputs Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = if (mode == TxLineMode.IMPEDANCE_MATCH) Icons.Default.Tune else Icons.Default.SettingsInputAntenna,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when (mode) {
                            TxLineMode.TERMINATED_LINE -> "Line & Load Parameters"
                            TxLineMode.IMPEDANCE_MATCH -> "Source, Load & Frequency"
                            TxLineMode.LINE_GEOMETRY -> "Physical Dimensions & Dielectric"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = freqMhzText,
                        onValueChange = { freqMhzText = it },
                        label = { Text("Freq (MHz)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("tx_input_freq")
                    )
                    if (mode != TxLineMode.LINE_GEOMETRY) {
                        OutlinedTextField(
                            value = z0Text,
                            onValueChange = { z0Text = it },
                            label = { Text("Line Z0 (Ω)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("tx_input_z0")
                        )
                    } else {
                        OutlinedTextField(
                            value = erText,
                            onValueChange = { erText = it },
                            label = { Text("εr (Dielectric)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f).testTag("tx_input_er")
                        )
                    }
                }

                when (mode) {
                    TxLineMode.TERMINATED_LINE -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rlText,
                                onValueChange = { rlText = it },
                                label = { Text("Load RL (Ω)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_rl")
                            )
                            OutlinedTextField(
                                value = xlText,
                                onValueChange = { xlText = it },
                                label = { Text("Load XL (±jΩ)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("tx_input_xl")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = lengthMmText,
                                onValueChange = { lengthMmText = it },
                                label = { Text("Length (mm)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_length")
                            )
                            OutlinedTextField(
                                value = vfText,
                                onValueChange = { vfText = it },
                                label = { Text("Velocity F.") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_vf")
                            )
                            OutlinedTextField(
                                value = attenText,
                                onValueChange = { attenText = it },
                                label = { Text("dB/100m") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_atten")
                            )
                        }
                    }

                    TxLineMode.IMPEDANCE_MATCH -> {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rsText,
                                onValueChange = { rsText = it },
                                label = { Text("Source RS (Ω)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_rs")
                            )
                            OutlinedTextField(
                                value = xsText,
                                onValueChange = { xsText = it },
                                label = { Text("Source XS (±jΩ)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("tx_input_xs")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = rlText,
                                onValueChange = { rlText = it },
                                label = { Text("Load RL (Ω)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_rl")
                            )
                            OutlinedTextField(
                                value = xlText,
                                onValueChange = { xlText = it },
                                label = { Text("Load XL (±jΩ)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("tx_input_xl")
                            )
                        }
                        OutlinedTextField(
                            value = vfText,
                            onValueChange = { vfText = it },
                            label = { Text("Velocity Factor (for λ/4 & Stub length)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth().testTag("tx_input_vf")
                        )
                    }

                    TxLineMode.LINE_GEOMETRY -> {
                        val (labelA, labelB) = when (geometry) {
                            TxGeometryType.COAXIAL -> "Core d (mm)" to "Shield D (mm)"
                            TxGeometryType.MICROSTRIP -> "Trace W (mm)" to "Sub. H (mm)"
                            TxGeometryType.TWIN_LEAD -> "Wire d (mm)" to "Spacing S (mm)"
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = dimAText,
                                onValueChange = { dimAText = it },
                                label = { Text(labelA) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_dim_a")
                            )
                            OutlinedTextField(
                                value = dimBText,
                                onValueChange = { dimBText = it },
                                label = { Text(labelB) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f).testTag("tx_input_dim_b")
                            )
                        }
                        if (geometry == TxGeometryType.MICROSTRIP) {
                            OutlinedTextField(
                                value = thicknessText,
                                onValueChange = { thicknessText = it },
                                label = { Text("Copper Thickness t (mm, 1oz = 0.035)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth().testTag("tx_input_thickness")
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }

    if (showSaveDialog) {
        SaveLabPresetDialog(
            title = "Save Tx Line Preset",
            name = saveName,
            onNameChange = { saveName = it },
            onDismiss = { showSaveDialog = false },
            onConfirm = {
                val label = saveName.trim().ifEmpty { "${mode.shortLabel} ${freqMhzText}MHz" }
                val summary = "${mode.shortLabel} • ${z0Text}Ω @ ${freqMhzText}MHz"
                onSavePreset(
                    TX_LINE_LAB_KEY,
                    label,
                    summary,
                    "$modeName|$topologyName|$geometryName|$z0Text|$freqMhzText|$lengthMmText|$vfText|$attenText|$rsText|$xsText|$rlText|$xlText|$erText|$dimAText|$dimBText|$thicknessText"
                )
                showSaveDialog = false
            }
        )
    }
}

@Composable
private fun TxMetricTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TxLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
