package com.example.ui.screens

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.storage.LabChartSeries
import com.example.data.storage.LabReportExporter
import com.example.data.storage.LabReportPayload
import com.example.domain.model.CircuitProject
import com.example.simulation.DomainSimulators
import com.example.simulation.ParametricSweepConfig
import com.example.simulation.ParametricSweepEngine
import com.example.simulation.ParametricSweepResult
import com.example.simulation.SimulationMode
import com.example.simulation.SweepScaleSpacing
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt

@Composable
fun ParametricSweepPanel(
    project: CircuitProject,
    nodeLabels: Map<Int, String>,
    availableNodes: List<Int>,
    defaultTargetNode: Int,
    modifier: Modifier = Modifier
) {
    val labColors = LocalLabColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val sweepableParts = remember(project.components) {
        ParametricSweepEngine.listSweepableParts(project)
    }

    if (sweepableParts.isEmpty() || availableNodes.isEmpty()) {
        Card(
            modifier = modifier.fillMaxWidth().testTag("sweep_empty_card"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Column(
                modifier = Modifier.padding(24.dp).fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
                Text(
                    "Add a resistor, capacitor, or inductor and run a simulation once to discover nodes for parametric sweeping.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var selectedPartId by remember(sweepableParts) {
        mutableStateOf(sweepableParts.first().instanceId)
    }
    val selectedPart = sweepableParts.firstOrNull { it.instanceId == selectedPartId } ?: sweepableParts.first()

    var startText by remember(selectedPart.instanceId, selectedPart.paramKey) {
        mutableStateOf(formatCleanDouble(ParametricSweepEngine.defaultBoundsFor(selectedPart).first))
    }
    var stopText by remember(selectedPart.instanceId, selectedPart.paramKey) {
        mutableStateOf(formatCleanDouble(ParametricSweepEngine.defaultBoundsFor(selectedPart).second))
    }
    var stepsText by remember { mutableStateOf("11") }
    var spacing by remember { mutableStateOf(SweepScaleSpacing.LOG) }
    var analysisMode by remember { mutableStateOf(SimulationMode.DC_OPERATING_POINT) }
    var targetNode by remember(defaultTargetNode, availableNodes) {
        mutableIntStateOf(if (defaultTargetNode in availableNodes) defaultTargetNode else availableNodes.first())
    }
    var sweepResult by remember(project.id) { mutableStateOf<ParametricSweepResult?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var cursorFrac by remember { mutableFloatStateOf(0.5f) }

    fun executeSweep() {
        val startVal = startText.toDoubleOrNull()
        val stopVal = stopText.toDoubleOrNull()
        val stepVal = stepsText.toIntOrNull()?.coerceIn(3, 31) ?: 11
        if (startVal == null || stopVal == null || abs(stopVal - startVal) < 1e-18) {
            errorMsg = "Enter valid distinct Start and Stop values."
            return
        }
        errorMsg = null
        isRunning = true
        val cfg = ParametricSweepConfig(
            componentId = selectedPart.instanceId,
            paramKey = selectedPart.paramKey,
            targetNode = targetNode,
            startValue = startVal,
            stopValue = stopVal,
            steps = stepVal,
            spacing = spacing,
            analysisMode = analysisMode
        )
        scope.launch {
            val res = withContext(Dispatchers.Default) {
                ParametricSweepEngine.runSweep(project, cfg)
            }
            sweepResult = res
            isRunning = false
            if (res == null) errorMsg = "Unable to sweep selected component."
        }
    }

    fun exportSweepPdf(res: ParametricSweepResult) {
        val nodeName = nodeLabels[res.targetNode] ?: "Node ${res.targetNode}"
        val chartPoints = res.points.map { pt ->
            pt.paramValue to (if (res.analysisMode == SimulationMode.TRANSIENT) pt.rmsV else pt.nodeVoltageDc)
        }
        val rows = buildList {
            add("Swept Part" to "${res.part.refDes} (${res.part.name})")
            add("Parameter" to "${res.part.paramLabel} (${res.part.unit.ifBlank { "unit" }})")
            add("Measured Node" to "$nodeName • ${res.metricLabel}")
            add("Range / Spacing" to "${DomainSimulators.formatEng(res.points.first().paramValue, res.part.unit)} .. ${DomainSimulators.formatEng(res.points.last().paramValue, res.part.unit)} (${res.spacing.label})")
            add("Min / Max" to "${String.format("%.3f", res.minMetricV)} V .. ${String.format("%.3f", res.maxMetricV)} V")
            add("Convergence" to "${res.convergedCount}/${res.points.size} steps")
            res.points.take(8).forEach { pt ->
                val y = if (res.analysisMode == SimulationMode.TRANSIENT) pt.rmsV else pt.nodeVoltageDc
                add(DomainSimulators.formatEng(pt.paramValue, res.part.unit) to "${String.format("%.3f", y)} V (P=${DomainSimulators.formatEng(pt.componentPowerW, "W")})")
            }
        }
        LabReportExporter.shareLabPdf(
            context,
            LabReportPayload(
                id = "param_sweep_${res.part.refDes}",
                title = "Parametric Sweep Report",
                category = "Virtual Oscilloscope",
                subtitle = "${res.part.refDes} vs $nodeName",
                formula = "${res.analysisMode.shortName} • ${res.spacing.label} Sweep (${res.points.size} steps)",
                keyValues = rows,
                chartTitle = "${res.metricLabel} vs ${res.part.refDes} (${res.part.unit})",
                chartXLabel = "${res.part.refDes} ${res.part.paramLabel} (${res.part.unit})",
                chartYUnit = "V",
                chartSeries = listOf(
                    LabChartSeries(
                        label = "$nodeName (${res.metricLabel})",
                        colorRgb = AndroidColor.rgb(37, 99, 235),
                        points = chartPoints
                    )
                )
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Component Selector Strip (R, C, L first)
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sweep Component (R / C / L)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    sweepableParts.forEach { part ->
                        FilterChip(
                            selected = part.instanceId == selectedPart.instanceId,
                            onClick = { selectedPartId = part.instanceId },
                            label = { Text("${part.refDes} (${DomainSimulators.formatEng(part.nominalValue, part.unit)})") },
                            modifier = Modifier.testTag("sweep_part_${part.refDes}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("Start (${selectedPart.unit.ifBlank { "val" }})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("sweep_start_input")
                    )
                    OutlinedTextField(
                        value = stopText,
                        onValueChange = { stopText = it },
                        label = { Text("Stop (${selectedPart.unit.ifBlank { "val" }})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("sweep_stop_input")
                    )
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Steps") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(72.dp).testTag("sweep_steps_input")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SweepScaleSpacing.entries.forEach { sp ->
                        FilterChip(
                            selected = spacing == sp,
                            onClick = { spacing = sp },
                            label = { Text(sp.label) },
                            modifier = Modifier.testTag("sweep_spacing_${sp.name.lowercase()}")
                        )
                    }
                    FilterChip(
                        selected = analysisMode == SimulationMode.DC_OPERATING_POINT,
                        onClick = { analysisMode = SimulationMode.DC_OPERATING_POINT },
                        label = { Text("DC OP") },
                        modifier = Modifier.testTag("sweep_mode_dc")
                    )
                    FilterChip(
                        selected = analysisMode == SimulationMode.TRANSIENT,
                        onClick = { analysisMode = SimulationMode.TRANSIENT },
                        label = { Text("Transient RMS") },
                        modifier = Modifier.testTag("sweep_mode_tran")
                    )
                    AssistChip(
                        onClick = {
                            val idx = availableNodes.indexOf(targetNode)
                            targetNode = availableNodes[(idx + 1) % availableNodes.size]
                        },
                        label = { Text("Probe: ${nodeLabels[targetNode] ?: "N$targetNode"}") },
                        modifier = Modifier.testTag("sweep_target_node_chip")
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }

                Button(
                    onClick = ::executeSweep,
                    enabled = !isRunning,
                    modifier = Modifier.fillMaxWidth().testTag("sweep_run_btn")
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isRunning) "Running Sweep..." else "Run Parametric Sweep")
                }
            }
        }

        val res = sweepResult
        if (res != null && res.points.isNotEmpty()) {
            val cursorIdx = (cursorFrac * (res.points.lastIndex)).roundToInt().coerceIn(0, res.points.lastIndex)
            val cursorPt = res.points[cursorIdx]
            val cursorY = if (res.analysisMode == SimulationMode.TRANSIENT) cursorPt.rmsV else cursorPt.nodeVoltageDc

            Card(
                modifier = Modifier.fillMaxWidth().testTag("sweep_results_card"),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${res.metricLabel} vs ${res.part.refDes}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Min ${String.format("%.3f", res.minMetricV)}V • Max ${String.format("%.3f", res.maxMetricV)}V • Δ${String.format("%.3f", res.maxMetricV - res.minMetricV)}V",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = labColors.voltagePositive
                            )
                        }
                        IconButton(
                            onClick = { exportSweepPdf(res) },
                            modifier = Modifier.testTag("sweep_share_pdf_btn")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = "Share Parametric Sweep PDF", tint = MaterialTheme.colorScheme.primary)
                        }
                    }

                    val textMeasurer = rememberTextMeasurer()
                    val plotBg = MaterialTheme.colorScheme.surfaceContainerLowest
                    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                    val axisTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    val traceColor = labColors.traceChannels[0]
                    val cursorColor = MaterialTheme.colorScheme.onSurface
                    val latestCursorChange by rememberUpdatedState<(Float) -> Unit>({ cursorFrac = it })

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(plotBg)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                            .testTag("sweep_plot_canvas")
                            .pointerInput(res.points.size) {
                                detectTapGestures { offset ->
                                    val padL = 44.dp.toPx()
                                    val padR = 12.dp.toPx()
                                    val pw = (size.width - padL - padR).coerceAtLeast(1f)
                                    latestCursorChange(((offset.x - padL) / pw).coerceIn(0f, 1f))
                                }
                            }
                            .pointerInput(res.points.size) {
                                detectDragGestures { change, _ ->
                                    change.consume()
                                    val padL = 44.dp.toPx()
                                    val padR = 12.dp.toPx()
                                    val pw = (size.width - padL - padR).coerceAtLeast(1f)
                                    latestCursorChange(((change.position.x - padL) / pw).coerceIn(0f, 1f))
                                }
                            }
                    ) {
                        Canvas(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
                            val padL = 44.dp.toPx()
                            val padR = 12.dp.toPx()
                            val padT = 12.dp.toPx()
                            val padB = 20.dp.toPx()
                            val w = (size.width - padL - padR).coerceAtLeast(1f)
                            val h = (size.height - padT - padB).coerceAtLeast(1f)

                            val ys = res.points.map { if (res.analysisMode == SimulationMode.TRANSIENT) it.rmsV else it.nodeVoltageDc }
                            val yMinRaw = ys.minOrNull() ?: 0.0
                            val yMaxRaw = ys.maxOrNull() ?: 1.0
                            val ySpan = (yMaxRaw - yMinRaw).takeIf { it > 1e-6 } ?: 1.0
                            val yLo = yMinRaw - ySpan * 0.08
                            val yHi = yMaxRaw + ySpan * 0.08

                            val axisStyle = TextStyle(color = axisTextColor, fontSize = 8.5.sp, fontFamily = JetBrainsMonoFontFamily)
                            for (g in 0..4) {
                                val frac = g / 4f
                                val gy = padT + h * frac
                                drawLine(gridColor, Offset(padL, gy), Offset(padL + w, gy), 1f)
                                val valLabel = String.format("%.2f", yHi - frac * (yHi - yLo))
                                val lay = textMeasurer.measure(valLabel, axisStyle, maxLines = 1)
                                drawText(lay, topLeft = Offset((padL - lay.size.width - 4.dp.toPx()).coerceAtLeast(2f), gy - lay.size.height / 2f))
                            }

                            val xMin = res.points.first().paramValue
                            val xMax = res.points.last().paramValue
                            val useLogX = res.spacing == SweepScaleSpacing.LOG && xMin > 0.0 && xMax > 0.0
                            fun xOf(v: Double): Float {
                                val norm = if (useLogX) {
                                    (log10(v) - log10(xMin)) / (log10(xMax) - log10(xMin)).coerceAtLeast(1e-9)
                                } else {
                                    (v - xMin) / (xMax - xMin).coerceAtLeast(1e-9)
                                }
                                return padL + (norm * w).toFloat().coerceIn(0f, w)
                            }
                            fun yOf(y: Double): Float {
                                val norm = ((y - yLo) / (yHi - yLo).coerceAtLeast(1e-9)).toFloat().coerceIn(0f, 1f)
                                return padT + h * (1f - norm)
                            }

                            val startLbl = textMeasurer.measure(DomainSimulators.formatEng(xMin, res.part.unit), axisStyle, maxLines = 1)
                            val endLbl = textMeasurer.measure(DomainSimulators.formatEng(xMax, res.part.unit), axisStyle, maxLines = 1)
                            drawText(startLbl, topLeft = Offset(padL, padT + h + 4.dp.toPx()))
                            drawText(endLbl, topLeft = Offset(padL + w - endLbl.size.width, padT + h + 4.dp.toPx()))

                            val path = Path()
                            res.points.forEachIndexed { idx, pt ->
                                val px = xOf(pt.paramValue)
                                val py = yOf(ys[idx])
                                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
                            }
                            drawPath(path, traceColor, style = Stroke(width = 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            res.points.forEachIndexed { idx, pt ->
                                drawCircle(traceColor, radius = 3.5f, center = Offset(xOf(pt.paramValue), yOf(ys[idx])))
                            }

                            val cx = xOf(cursorPt.paramValue)
                            val cy = yOf(ys[cursorIdx])
                            drawLine(cursorColor.copy(alpha = 0.65f), Offset(cx, padT), Offset(cx, padT + h), 1.5f)
                            drawCircle(cursorColor, radius = 5.5f, center = Offset(cx, cy))
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "${res.part.refDes} = ${DomainSimulators.formatEng(cursorPt.paramValue, res.part.unit)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.testTag("sweep_cursor_readout")
                        )
                        Text(
                            "${String.format("%.3f", cursorY)} V • P=${DomainSimulators.formatEng(cursorPt.componentPowerW, "W")}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

private fun formatCleanDouble(v: Double): String = when {
    v == 0.0 -> "0"
    abs(v) >= 100.0 -> String.format("%.1f", v).trimEnd('0').trimEnd('.')
    abs(v) >= 1.0 -> String.format("%.3f", v).trimEnd('0').trimEnd('.')
    else -> String.format("%.6g", v)
}
