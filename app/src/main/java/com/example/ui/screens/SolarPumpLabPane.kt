package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.settings.SavedLabPreset
import com.example.data.storage.ClientJobStore
import com.example.data.storage.SolarPumpPdfExporter
import com.example.data.storage.SolarPumpReportMeta
import com.example.domain.calculators.SolarPumpEngine
import com.example.domain.calculators.SolarPumpEngine.PipeMaterial
import com.example.domain.calculators.SolarPumpEngine.PumpTab
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.util.Locale

private const val PUMP_LAB_KEY = "solar_pump_lab"

@Composable
fun SolarPumpLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lab = LocalLabColors.current

    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var jobCode by rememberSaveable { mutableStateOf(activeJob?.jobCode ?: "PUMP-2026-01") }
    var clientName by rememberSaveable { mutableStateOf(activeJob?.clientName ?: "Agricultural Irrigation Client") }
    var siteLocation by rememberSaveable { mutableStateOf(activeJob?.siteLocation ?: "Bogura, Bangladesh") }
    var contactEmail by rememberSaveable { mutableStateOf(activeJob?.contactEmail ?: "") }

    var tabName by rememberSaveable { mutableStateOf(PumpTab.HEAD_FLOW.name) }

    // Shared Head/Flow Inputs
    var dailyM3 by rememberSaveable { mutableStateOf("120") }
    var pumpHrs by rememberSaveable { mutableStateOf("5.5") }
    var staticLift by rememberSaveable { mutableStateOf("28") }
    var drawdown by rememberSaveable { mutableStateOf("6") }
    var tankH by rememberSaveable { mutableStateOf("8") }
    var pipeLen by rememberSaveable { mutableStateOf("180") }
    var pipeDia by rememberSaveable { mutableStateOf("63") }
    var pipeMatName by rememberSaveable { mutableStateOf(PipeMaterial.PVC_HDPE.name) }
    var fittingsPct by rememberSaveable { mutableStateOf("12") }
    var pumpEff by rememberSaveable { mutableStateOf("62") }
    var motorEff by rememberSaveable { mutableStateOf("84") }

    // PV & VFD Inputs
    var motorKw by rememberSaveable { mutableStateOf("5.5") }
    var motorV by rememberSaveable { mutableStateOf("400") }
    var is3ph by rememberSaveable { mutableStateOf(true) }
    var panelWp by rememberSaveable { mutableStateOf(activeJob?.let { fmt(it.panelWatts, 0) } ?: "550") }
    var panelVmp by rememberSaveable { mutableStateOf("41.6") }
    var panelVoc by rememberSaveable { mutableStateOf("49.8") }
    var dcAc by rememberSaveable { mutableStateOf("1.35") }
    var minAmb by rememberSaveable { mutableStateOf("5") }

    // Affinity Inputs
    var qRated by rememberSaveable { mutableStateOf("22") }
    var hRated by rememberSaveable { mutableStateOf("45") }
    var pRated by rememberSaveable { mutableStateOf("5.5") }
    var freq by rememberSaveable { mutableStateOf(40f) }

    var statusMsg by remember { mutableStateOf("") }
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val hint = initialPrefill["tab"]
            if (hint != null && PumpTab.entries.any { it.name == hint }) tabName = hint
            initialPrefill["clientName"]?.takeIf { it.isNotBlank() }?.let { clientName = it }
            initialPrefill["siteLocation"]?.takeIf { it.isNotBlank() }?.let { siteLocation = it }
            initialPrefill["jobCode"]?.takeIf { it.isNotBlank() }?.let { jobCode = it }
            initialPrefill["contactEmail"]?.takeIf { it.isNotBlank() }?.let { contactEmail = it }
            initialPrefill["panelWatts"]?.takeIf { it.isNotBlank() }?.let { panelWp = it }
            initialPrefill["modVmp"]?.takeIf { it.isNotBlank() }?.let { panelVmp = it }
            initialPrefill["modVoc"]?.takeIf { it.isNotBlank() }?.let { panelVoc = it }
            statusMsg = "Loaded project details for $clientName."
        }
    }

    val mat = PipeMaterial.entries.firstOrNull { it.name == pipeMatName } ?: PipeMaterial.PVC_HDPE
    val headFlowResult = remember(dailyM3, pumpHrs, staticLift, drawdown, tankH, pipeLen, pipeDia, mat, fittingsPct, pumpEff, motorEff) {
        SolarPumpEngine.computeHeadFlow(
            dailyVolumeM3 = dailyM3.toDoubleOrNull() ?: 0.0,
            effectivePumpHours = pumpHrs.toDoubleOrNull() ?: 0.0,
            staticLiftM = staticLift.toDoubleOrNull() ?: 0.0,
            drawdownM = drawdown.toDoubleOrNull() ?: 0.0,
            deliveryTankHeightM = tankH.toDoubleOrNull() ?: 0.0,
            pipeLengthM = pipeLen.toDoubleOrNull() ?: 0.0,
            pipeInnerDiaMm = pipeDia.toDoubleOrNull() ?: 0.0,
            pipeMaterial = mat,
            fittingsPct = fittingsPct.toDoubleOrNull() ?: 12.0,
            pumpEffPct = pumpEff.toDoubleOrNull() ?: 62.0,
            motorEffPct = motorEff.toDoubleOrNull() ?: 84.0
        )
    }

    val pvVfdResult = remember(motorKw, motorV, is3ph, panelWp, panelVmp, panelVoc, dcAc, minAmb, dailyM3) {
        SolarPumpEngine.computePvVfdSizing(
            motorKw = motorKw.toDoubleOrNull() ?: 5.5,
            motorVoltageV = motorV.toDoubleOrNull() ?: 400.0,
            isThreePhase = is3ph,
            panelWp = panelWp.toDoubleOrNull() ?: 550.0,
            panelVmpV = panelVmp.toDoubleOrNull() ?: 41.6,
            panelVocV = panelVoc.toDoubleOrNull() ?: 49.8,
            dcAcRatio = dcAc.toDoubleOrNull() ?: 1.35,
            minAmbientC = minAmb.toDoubleOrNull() ?: 5.0,
            expectedDailyM3 = dailyM3.toDoubleOrNull() ?: 120.0
        )
    }

    val affinityResult = remember(qRated, hRated, pRated, freq) {
        SolarPumpEngine.computeAffinityCurve(
            ratedFlowM3Hr = qRated.toDoubleOrNull() ?: 22.0,
            ratedHeadM = hRated.toDoubleOrNull() ?: 45.0,
            ratedPowerKw = pRated.toDoubleOrNull() ?: 5.5,
            ratedFreqHz = 50.0,
            activeFreqHz = freq.toDouble()
        )
    }

    fun buildReportMeta(): SolarPumpReportMeta = SolarPumpReportMeta(
        jobCode = jobCode.trim().ifBlank { "PUMP-2026-01" },
        clientName = clientName.trim().ifBlank { "Solar Irrigation Client" },
        siteLocation = siteLocation.trim().ifBlank { "Bangladesh" },
        contactEmail = contactEmail.trim(),
        pipeDescription = "${mat.label.substringBefore(" (")} ${pipeDia}mm",
        dailyVolumeM3 = dailyM3.toDoubleOrNull() ?: 120.0,
        pumpHoursPerDay = pumpHrs.toDoubleOrNull() ?: 5.5
    )

    val activeTab = PumpTab.entries.firstOrNull { it.name == tabName } ?: PumpTab.HEAD_FLOW
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == PUMP_LAB_KEY } }

    Column(modifier = modifier.fillMaxSize().testTag("solar_pump_lab_pane"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PumpTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("pump_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Top Deliverable Action Bar (PDF Export, Copy Summary, Email Client)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button(
                onClick = {
                    if (!headFlowResult.isValid || !pvVfdResult.isValid) {
                        statusMsg = "Enter valid hydraulic and PV/VFD specs before exporting."
                    } else {
                        val meta = buildReportMeta()
                        val res = SolarPumpPdfExporter.sharePdf(context, meta, headFlowResult, pvVfdResult, affinityResult)
                        statusMsg = res.fold(
                            onSuccess = { "Solar Pump PDF exported: ${it.name}" },
                            onFailure = { "PDF export failed: ${it.message}" }
                        )
                    }
                },
                modifier = Modifier.weight(1.25f).minimumInteractiveComponentSize().testTag("pump_export_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(5.dp))
                Text("Pump PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = {
                    val summary = SolarPumpPdfExporter.formatSummary(buildReportMeta(), headFlowResult, pvVfdResult, affinityResult)
                    (context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)
                        ?.setPrimaryClip(ClipData.newPlainText("Solar Pump Sizing", summary))
                    statusMsg = "Copied Solar Pump & VFD sizing summary."
                },
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("pump_copy_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Copy", maxLines = 1)
            }
            IconButton(
                onClick = {
                    SolarPumpPdfExporter.shareEmailSummary(context, buildReportMeta(), headFlowResult, pvVfdResult, affinityResult)
                        .onSuccess { statusMsg = "Prepared email summary for $clientName." }
                        .onFailure { statusMsg = "Email share failed: ${it.message}" }
                },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("pump_email_btn")
            ) {
                Icon(Icons.Default.Email, contentDescription = "Email Solar Pump Report")
            }
            IconButton(
                onClick = { showSave = true },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("pump_save_preset_btn")
            ) {
                Icon(Icons.Default.BookmarkAdd, contentDescription = "Save Solar Pump Preset")
            }
        }
        if (statusMsg.isNotBlank()) {
            Text(statusMsg, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.testTag("pump_status_text"))
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                PumpTab.HEAD_FLOW -> HeadFlowSubPane(
                    activeJob = activeJob,
                    dailyM3 = dailyM3, onDailyM3 = { dailyM3 = it },
                    pumpHrs = pumpHrs, onPumpHrs = { pumpHrs = it },
                    staticLift = staticLift, onStaticLift = { staticLift = it },
                    drawdown = drawdown, onDrawdown = { drawdown = it },
                    tankH = tankH, onTankH = { tankH = it },
                    pipeLen = pipeLen, onPipeLen = { pipeLen = it },
                    pipeDia = pipeDia, onPipeDia = { pipeDia = it },
                    mat = mat, onPipeMatName = { pipeMatName = it },
                    fittingsPct = fittingsPct, onFittingsPct = { fittingsPct = it },
                    pumpEff = pumpEff, onPumpEff = { pumpEff = it },
                    motorEff = motorEff, onMotorEff = { motorEff = it },
                    result = headFlowResult,
                    pvVfdResult = pvVfdResult,
                    savedPresets = labPresets.filter { it.data.startsWith("PUMP_HF|") },
                    onDeletePreset = onDeletePreset,
                    onReportSnapshot = onReportSnapshot,
                    onApplyMotorToVfd = {
                        motorKw = fmt(headFlowResult.recommendedMotorKw, 2)
                        pRated = fmt(headFlowResult.recommendedMotorKw, 2)
                        qRated = fmt(headFlowResult.flowM3PerHr, 1)
                        hRated = fmt(headFlowResult.totalDynamicHeadM, 1)
                        statusMsg = "Applied ${motorKw} kW motor, ${qRated} m³/h & ${hRated} m TDH to PV/VFD & Affinity tabs."
                    },
                    onLoadJob = { job ->
                        jobCode = job.jobCode
                        clientName = job.clientName
                        siteLocation = job.siteLocation
                        contactEmail = job.contactEmail
                        panelWp = fmt(job.panelWatts, 0)
                        statusMsg = "Loaded ${job.jobCode} (${job.clientName}, ${panelWp}W modules)."
                    },
                    onSyncJob = {
                        activeJob = ClientJobStore.syncSizingToActiveJob(
                            context = context,
                            systemKwp = pvVfdResult.recommendedPvKw.takeIf { it > 0 } ?: headFlowResult.recommendedPvKw,
                            inverterModel = "Solar Pump VFD ${fmt(pvVfdResult.vfdRatedKw, 1)} kW (${pvVfdResult.seriesCount}s${pvVfdResult.parallelStrings}p)"
                        )
                        statusMsg = "Synced ${fmt(pvVfdResult.recommendedPvKw, 2)} kWp Solar Pump VFD to active job."
                    },
                    onHandoffToLab = { target, extra ->
                        val enriched = extra + mapOf(
                            "clientName" to clientName,
                            "siteLocation" to siteLocation,
                            "jobCode" to jobCode
                        )
                        onHandoffToLab(target, enriched)
                    }
                )
                PumpTab.PV_VFD -> PvVfdSubPane(
                    motorKw = motorKw, onMotorKw = { motorKw = it },
                    motorV = motorV, onMotorV = { motorV = it },
                    is3ph = is3ph, onIs3ph = { is3ph = it },
                    panelWp = panelWp, onPanelWp = { panelWp = it },
                    panelVmp = panelVmp, onPanelVmp = { panelVmp = it },
                    panelVoc = panelVoc, onPanelVoc = { panelVoc = it },
                    dcAc = dcAc, onDcAc = { dcAc = it },
                    minAmb = minAmb, onMinAmb = { minAmb = it },
                    result = pvVfdResult,
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                PumpTab.AFFINITY -> AffinitySubPane(
                    qRated = qRated, onQRated = { qRated = it },
                    hRated = hRated, onHRated = { hRated = it },
                    pRated = pRated, onPRated = { pRated = it },
                    freq = freq, onFreq = { freq = it },
                    result = affinityResult,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Solar Pump Preset", name = saveName, onNameChange = { saveName = it }, onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${dailyM3}m3 Pump" }
                onSavePreset(PUMP_LAB_KEY, lbl, "${fmt(headFlowResult.recommendedMotorHp, 1)}HP · ${fmt(headFlowResult.totalDynamicHeadM, 0)}m", "PUMP_HF|$dailyM3|$staticLift|$pipeLen|$pipeDia|${mat.name}")
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun HeadFlowSubPane(
    activeJob: com.example.data.storage.ClientJobFolder?,
    dailyM3: String, onDailyM3: (String) -> Unit,
    pumpHrs: String, onPumpHrs: (String) -> Unit,
    staticLift: String, onStaticLift: (String) -> Unit,
    drawdown: String, onDrawdown: (String) -> Unit,
    tankH: String, onTankH: (String) -> Unit,
    pipeLen: String, onPipeLen: (String) -> Unit,
    pipeDia: String, onPipeDia: (String) -> Unit,
    mat: PipeMaterial, onPipeMatName: (String) -> Unit,
    fittingsPct: String, onFittingsPct: (String) -> Unit,
    pumpEff: String, onPumpEff: (String) -> Unit,
    motorEff: String, onMotorEff: (String) -> Unit,
    result: SolarPumpEngine.HeadFlowResult,
    pvVfdResult: SolarPumpEngine.PvVfdPumpResult,
    savedPresets: List<SavedLabPreset>,
    onDeletePreset: (String) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onApplyMotorToVfd: () -> Unit,
    onLoadJob: (com.example.data.storage.ClientJobFolder) -> Unit,
    onSyncJob: () -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "TDH" to "${fmt(result.totalDynamicHeadM, 1)} m (Static ${fmt(result.staticHeadM, 1)} m)",
                    "Flow Rate" to "${fmt(result.flowM3PerHr, 1)} m³/h (${fmt(result.flowLpm, 0)} L/min)",
                    "Pump Motor" to "${fmt(result.recommendedMotorHp, 1)} HP (${fmt(result.recommendedMotorKw, 2)} kW)",
                    "Recommended PV" to "${fmt(result.recommendedPvKw, 2)} kWp"
                ),
                "TDH = H_stat + hf + h_fit | P_hyd = ρ·g·Q·TDH / 1000"
            )
        }
    }

    activeJob?.let { job ->
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("pump_active_job_strip")
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.FolderShared, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                Column(Modifier.weight(1f)) {
                    Text("${job.jobCode} · ${job.clientName}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${fmt(job.panelWatts, 0)}Wp · ${job.siteLocation}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                TextButton(onClick = { onLoadJob(job) }, modifier = Modifier.minimumInteractiveComponentSize().testTag("pump_load_job_btn")) {
                    Text("Load", maxLines = 1)
                }
                TextButton(onClick = onSyncJob, modifier = Modifier.minimumInteractiveComponentSize().testTag("pump_sync_job_btn")) {
                    Text("Sync PV", maxLines = 1)
                }
            }
        }
    }

    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AssistChip(onClick = { onDailyM3("60"); onStaticLift("18"); onPipeLen("90"); onPipeDia("50") }, label = { Text("Farm 60 m³/d") })
        AssistChip(onClick = { onDailyM3("120"); onStaticLift("28"); onPipeLen("180"); onPipeDia("63") }, label = { Text("Irrig 120 m³/d") })
        AssistChip(onClick = { onDailyM3("240"); onStaticLift("45"); onPipeLen("300"); onPipeDia("90") }, label = { Text("Deep Well 240 m³/d") })
    }

    if (savedPresets.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                InputChip(
                    selected = false,
                    onClick = {
                        val parts = p.data.split("|")
                        if (parts.size >= 6) {
                            onDailyM3(parts[1]); onStaticLift(parts[2]); onPipeLen(parts[3]); onPipeDia(parts[4]); onPipeMatName(parts[5])
                        }
                    },
                    label = { Text(p.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    trailingIcon = {
                        IconButton(onClick = { onDeletePreset(p.id) }, modifier = Modifier.minimumInteractiveComponentSize()) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(16.dp))
                        }
                    }
                )
            }
        }
    }

    if (!result.isValid) {
        PumpWarning(result.warning)
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth().testTag("pump_hf_result_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("TDH, Hydraulic & Solar Pump Sizing", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("Total Head (TDH)", "${fmt(result.totalDynamicHeadM, 1)} m", "Fric +${fmt(result.frictionLossM + result.fittingsLossM, 1)} m", Modifier.weight(1f))
                    PumpMetric("Design Flow", "${fmt(result.flowM3PerHr, 1)} m³/h", "${fmt(result.flowLpm, 0)} L/min · ${fmt(result.flowVelocityMs, 2)} m/s", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("Pump Motor", "${fmt(result.recommendedMotorHp, 1)} HP", "${fmt(result.recommendedMotorKw, 2)} kW · ${fmt(result.recommendedCableMm2, 0)} mm²", Modifier.weight(1f), accent = lab.logicHigh)
                    PumpMetric("Solar PV Array", "${fmt(result.recommendedPvKw, 2)} kWp", "P_in ${fmt(result.motorInputKw, 2)} kW", Modifier.weight(1f))
                }
                Text(result.velocityAdvice, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                TextButton(onClick = onApplyMotorToVfd, modifier = Modifier.align(Alignment.End).testTag("pump_sync_vfd_tabs_btn")) {
                    Text("Sync ${fmt(result.recommendedMotorKw, 2)} kW -> VFD & Affinity Tabs", maxLines = 1)
                }
            }
        }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    val pvVal = if (pvVfdResult.isValid) pvVfdResult.recommendedPvKw else result.recommendedPvKw
                    onHandoffToLab(
                        "mppt_lab",
                        mapOf(
                            "tab" to "STRING_WINDOW",
                            "arrayKw" to fmt(pvVal, 2),
                            "ns" to pvVfdResult.seriesCount.toString(),
                            "np" to pvVfdResult.parallelStrings.toString()
                        )
                    )
                },
                modifier = Modifier.testTag("pump_handoff_mppt")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("MPPT String Lab", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    onHandoffToLab(
                        "motor_vfd_cable_lab",
                        mapOf(
                            "tab" to "CABLE",
                            "invKw" to fmt(result.recommendedMotorKw, 2),
                            "voltageV" to "400",
                            "isThreePhase" to "true",
                            "source" to "Solar Pump (${fmt(result.recommendedMotorHp, 1)}HP)"
                        )
                    )
                },
                modifier = Modifier.testTag("pump_handoff_motor")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("AC Breaker & Cable", maxLines = 1)
            }
            OutlinedButton(
                onClick = {
                    onHandoffToLab(
                        "solar_boq_lab",
                        mapOf("arrayKw" to fmt(result.recommendedPvKw, 2))
                    )
                },
                modifier = Modifier.testTag("pump_handoff_boq_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Proposal BOQ", maxLines = 1)
            }
        }
    }

    PumpCard("Well, Tank & Pipe Parameters") {
        PumpTwoCol("Daily Vol (m³)", dailyM3, onDailyM3, "Pump Hours/d", pumpHrs, onPumpHrs)
        PumpTwoCol("Static Lift (m)", staticLift, onStaticLift, "Drawdown (m)", drawdown, onDrawdown)
        PumpTwoCol("Tank Height (m)", tankH, onTankH, "Pipe Len (m)", pipeLen, onPipeLen)
        PumpTwoCol("Pipe ID (mm)", pipeDia, onPipeDia, "Fittings (%)", fittingsPct, onFittingsPct)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PipeMaterial.entries.forEach { m ->
                FilterChip(selected = mat == m, onClick = { onPipeMatName(m.name) }, label = { Text(m.label, maxLines = 1) })
            }
        }
        PumpTwoCol("Pump Eff (%)", pumpEff, onPumpEff, "Motor Eff (%)", motorEff, onMotorEff)
    }
}

@Composable
private fun PvVfdSubPane(
    motorKw: String, onMotorKw: (String) -> Unit,
    motorV: String, onMotorV: (String) -> Unit,
    is3ph: Boolean, onIs3ph: (Boolean) -> Unit,
    panelWp: String, onPanelWp: (String) -> Unit,
    panelVmp: String, onPanelVmp: (String) -> Unit,
    panelVoc: String, onPanelVoc: (String) -> Unit,
    dcAc: String, onDcAc: (String) -> Unit,
    minAmb: String, onMinAmb: (String) -> Unit,
    result: SolarPumpEngine.PvVfdPumpResult,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "PV Array" to "${result.seriesCount}s${result.parallelStrings}p (${fmt(result.recommendedPvKw, 2)} kWp)",
                    "VFD Rating" to "${fmt(result.vfdRatedKw, 1)} kW (FLA ${fmt(result.motorFlaA, 1)} A)",
                    "String Vmp/Voc" to "${fmt(result.stringVmpV, 0)} / ${fmt(result.stringVocColdV, 0)} V"
                ),
                "VFD DC Bus target ≈ √2 × V_ac ≈ 560 V (3φ 400V) / 320 V (1φ 230V)"
            )
        }
    }

    if (!result.isValid) {
        PumpWarning(result.warning)
    } else {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("pump_vfd_result_card")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("PV Configuration", "${result.seriesCount}s${result.parallelStrings}p", "${result.moduleCount} mods · ${fmt(result.recommendedPvKw, 2)} kWp", Modifier.weight(1f), accent = lab.logicHigh)
                    PumpMetric("Solar Pump VFD", "${fmt(result.vfdRatedKw, 1)} kW", "FLA ${fmt(result.motorFlaA, 1)} A · DC/AC ${fmt(result.dcAcOversizeRatio, 2)}", Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PumpMetric("String Vmp", "${fmt(result.stringVmpV, 0)} V", "Start ≥ ${fmt(result.minStartFreqHz, 0)} Hz", Modifier.weight(1f))
                    PumpMetric("Cold Voc", "${fmt(result.stringVocColdV, 0)} V", "Check VFD max DC", Modifier.weight(1f))
                }
                Text(result.advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        OutlinedButton(
            onClick = {
                onHandoffToLab(
                    "mppt_lab",
                    mapOf(
                        "tab" to "STRING_WINDOW",
                        "arrayKw" to fmt(result.recommendedPvKw, 2),
                        "ns" to result.seriesCount.toString(),
                        "np" to result.parallelStrings.toString(),
                        "modVmp" to panelVmp,
                        "modVoc" to panelVoc
                    )
                )
            }
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Verify Voc Window in MPPT Lab", maxLines = 1)
        }
    }

    PumpCard("Pump Motor & PV Module") {
        PumpTwoCol("Motor (kW)", motorKw, onMotorKw, "Voltage (V)", motorV, onMotorV)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("3-Phase Submersible Motor", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = is3ph, onCheckedChange = { onIs3ph(it); onMotorV(if (it) "400" else "230") })
        }
        PumpTwoCol("Panel Wp (W)", panelWp, onPanelWp, "DC/AC Ratio", dcAc, onDcAc)
        PumpTwoCol("Panel Vmp (V)", panelVmp, onPanelVmp, "Panel Voc (V)", panelVoc, onPanelVoc)
        OutlinedTextField(value = minAmb, onValueChange = onMinAmb, label = { Text("Min Ambient (°C)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun AffinitySubPane(
    qRated: String, onQRated: (String) -> Unit,
    hRated: String, onHRated: (String) -> Unit,
    pRated: String, onPRated: (String) -> Unit,
    freq: Float, onFreq: (Float) -> Unit,
    result: SolarPumpEngine.AffinityResult,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    LaunchedEffect(result) {
        if (result.isValid) {
            onReportSnapshot(
                listOf(
                    "VFD Freq" to "${fmt(result.activeFreqHz, 0)} Hz",
                    "Flow / Head" to "${fmt(result.flowAtFreqM3Hr, 1)} m³/h · ${fmt(result.headAtFreqM, 1)} m",
                    "Power / Saving" to "${fmt(result.powerAtFreqKw, 2)} kW (−${fmt(result.powerSavingPct, 0)}%)"
                ),
                "Affinity Laws: Q ∝ f | H ∝ f² | P ∝ f³"
            )
        }
    }

    if (!result.isValid) {
        PumpWarning(result.warning)
    } else {
        Surface(shape = RoundedCornerShape(12.dp), color = cs.surfaceContainerLow, border = BorderStroke(1.dp, cs.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("pump_affinity_chart")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Pump Affinity Laws vs VFD Frequency (Q ∝ f, H ∝ f², P ∝ f³)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                Canvas(modifier = Modifier.fillMaxWidth().height(150.dp)) {
                    val pad = 10f
                    val w = (size.width - pad * 2).coerceAtLeast(1f)
                    val h = (size.height - pad * 2).coerceAtLeast(1f)
                    fun xOf(f: Double) = (pad + ((f - 20.0) / 40.0) * w).toFloat()
                    fun yOf(pct: Double) = (pad + h - (pct / 180.0).coerceIn(0.0, 1.0) * h).toFloat()
                    val pts = result.curve
                    if (pts.size > 1) {
                        val qPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().flowPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.flowPct)) } }
                        val hPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().headPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.headPct)) } }
                        val pPath = Path().apply { moveTo(xOf(pts.first().freqHz), yOf(pts.first().powerPct)); pts.drop(1).forEach { lineTo(xOf(it.freqHz), yOf(it.powerPct)) } }
                        drawPath(qPath, lab.logicHigh, style = Stroke(3.5f))
                        drawPath(hPath, lab.warningColor, style = Stroke(3.5f))
                        drawPath(pPath, cs.primary, style = Stroke(3.5f))
                    }
                    val xCur = xOf(freq.toDouble())
                    drawLine(cs.onSurfaceVariant, Offset(xCur, pad), Offset(xCur, pad + h), strokeWidth = 2f)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    ChartLegendDot(lab.logicHigh, "Flow ${fmt(result.flowAtFreqM3Hr, 1)} m³/h")
                    ChartLegendDot(lab.warningColor, "Head ${fmt(result.headAtFreqM, 1)} m")
                    ChartLegendDot(cs.primary, "P ${fmt(result.powerAtFreqKw, 2)} kW (−${fmt(result.powerSavingPct, 0)}%)")
                }
                Slider(value = freq, onValueChange = onFreq, valueRange = 20f..60f, modifier = Modifier.fillMaxWidth().testTag("pump_freq_slider"))
            }
        }
    }

    PumpCard("Rated Pump Point (at 50 Hz)") {
        PumpTwoCol("Flow (m³/h)", qRated, onQRated, "Head (m)", hRated, onHRated)
        OutlinedTextField(value = pRated, onValueChange = onPRated, label = { Text("Rated Power (kW)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun PumpCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun PumpTwoCol(lA: String, vA: String, oA: (String) -> Unit, lB: String, vB: String, oB: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = vA, onValueChange = oA, label = { Text(lA, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        OutlinedTextField(value = vB, onValueChange = oB, label = { Text(lB, maxLines = 1, overflow = TextOverflow.Ellipsis) }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
    }
}

@Composable
private fun PumpMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = modifier) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun PumpWarning(msg: String) {
    val lab = LocalLabColors.current
    Surface(shape = RoundedCornerShape(12.dp), color = lab.warningColor.copy(alpha = 0.12f), border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Warning, contentDescription = "Input warning", tint = lab.warningColor)
            Text(msg, style = MaterialTheme.typography.bodySmall)
        }
    }
}
