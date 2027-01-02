package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.storage.ClientJobStore
import com.example.data.storage.CompanyBrandingStore
import com.example.data.storage.RccLayoutPdfExporter
import com.example.data.storage.SavedRccLayout
import com.example.domain.calculators.ObstacleKind
import com.example.domain.calculators.PanelOrientation
import com.example.domain.calculators.PanelShadeState
import com.example.domain.calculators.RccLayoutInput
import com.example.domain.calculators.RccMountingType
import com.example.domain.calculators.RccSolarLayoutEngine
import com.example.domain.calculators.RoofObstacle
import com.example.domain.calculators.ShadeSeason
import com.example.domain.reference.SolarEquipmentCatalog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

private enum class RccDesignTab(val label: String) {
    ROOF_RCC("Roof & RCC"),
    PV_PITCH("PV & Pitch"),
    OBSTACLES("Shade Obstacles"),
    BOM_SPEC("BOM & Spec")
}

@Composable
fun RccSolarLayoutPane(
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val lab = LocalLabColors.current

    var activeTabName by rememberSaveable { mutableStateOf(RccDesignTab.ROOF_RCC.name) }
    val activeTab = RccDesignTab.entries.firstOrNull { it.name == activeTabName } ?: RccDesignTab.ROOF_RCC

    // RCC Roof & Structural Inputs
    var roofLenStr by rememberSaveable { mutableStateOf("24.0") }
    var roofWidStr by rememberSaveable { mutableStateOf("16.0") }
    var parapetHStr by rememberSaveable { mutableStateOf("1.05") }
    var setbackStr by rememberSaveable { mutableStateOf("0.9") }
    var walkwayWidStr by rememberSaveable { mutableStateOf("1.0") }
    var hasWalkway by rememberSaveable { mutableStateOf(true) }
    var latStr by rememberSaveable { mutableStateOf("23.81") }
    var windMsStr by rememberSaveable { mutableStateOf("45") }
    var allowKnStr by rememberSaveable { mutableStateOf("1.20") }
    var mountingName by rememberSaveable { mutableStateOf(RccMountingType.BALLAST.name) }

    // PV & Pitch Inputs
    var modWpStr by rememberSaveable { mutableStateOf("585") }
    var modLenStr by rememberSaveable { mutableStateOf("2.278") }
    var modWidStr by rememberSaveable { mutableStateOf("1.134") }
    var modKgStr by rememberSaveable { mutableStateOf("28.5") }
    var orientationName by rememberSaveable { mutableStateOf(PanelOrientation.PORTRAIT.name) }
    var tiltStr by rememberSaveable { mutableStateOf("15.0") }
    var autoPitch by rememberSaveable { mutableStateOf(true) }
    var manualPitchStr by rememberSaveable { mutableStateOf("2.60") }
    var autoSkipHeavy by rememberSaveable { mutableStateOf(false) }

    // Sun & Shade Simulation Controls
    var seasonName by rememberSaveable { mutableStateOf(ShadeSeason.WINTER_SOLSTICE.name) }
    var sunHour by remember { mutableFloatStateOf(10.0f) }

    // Obstacles state
    var obstacles by remember { mutableStateOf(RccLayoutInput.defaultObstacles()) }
    var showObsEditor by remember { mutableStateOf(false) }
    var editObsId by remember { mutableStateOf<String?>(null) }
    var editObsName by remember { mutableStateOf("") }
    var editObsKind by remember { mutableStateOf(ObstacleKind.WATER_TANK) }
    var editObsX by remember { mutableStateOf("6.0") }
    var editObsY by remember { mutableStateOf("1.0") }
    var editObsW by remember { mutableStateOf("3.0") }
    var editObsD by remember { mutableStateOf("2.5") }
    var editObsH by remember { mutableStateOf("3.2") }
    var statusBanner by remember { mutableStateOf("") }
    var layoutName by rememberSaveable { mutableStateOf("Dhaka RCC Rooftop") }
    var savedLayouts by remember { mutableStateOf(RccLayoutPdfExporter.loadLayouts(context)) }
    var activeJob by remember { mutableStateOf(ClientJobStore.getActiveJob(context)) }
    var showSavedBar by remember { mutableStateOf(false) }
    var showSaveEditor by remember { mutableStateOf(false) }

    LaunchedEffect(initialPrefill) {
        if (initialPrefill.isNotEmpty()) {
            val client = initialPrefill["clientName"].orEmpty()
            val site = initialPrefill["siteLocation"].orEmpty()
            if (client.isNotBlank()) {
                layoutName = if (site.isNotBlank()) "$client (${site.substringBefore(',')})" else client
            }
            initialPrefill["panelWatts"]?.takeIf { it.isNotBlank() }?.let { modWpStr = it }
            initialPrefill["roofLengthM"]?.takeIf { it.isNotBlank() }?.let { roofLenStr = it }
            initialPrefill["roofWidthM"]?.takeIf { it.isNotBlank() }?.let { roofWidStr = it }
            activeJob = ClientJobStore.getActiveJob(context)
        }
    }

    val season = ShadeSeason.entries.firstOrNull { it.name == seasonName } ?: ShadeSeason.WINTER_SOLSTICE
    val orientation = PanelOrientation.entries.firstOrNull { it.name == orientationName } ?: PanelOrientation.PORTRAIT
    val mounting = RccMountingType.entries.firstOrNull { it.name == mountingName } ?: RccMountingType.BALLAST

    val roofL = roofLenStr.toDoubleOrNull()?.coerceIn(4.0, 200.0) ?: 24.0
    val roofW = roofWidStr.toDoubleOrNull()?.coerceIn(4.0, 200.0) ?: 16.0

    val layoutInput = remember(
        roofL, roofW, parapetHStr, setbackStr, walkwayWidStr, hasWalkway, latStr,
        windMsStr, allowKnStr, mounting, modWpStr, modLenStr, modWidStr, modKgStr,
        orientation, tiltStr, autoPitch, manualPitchStr, autoSkipHeavy, season, sunHour, obstacles
    ) {
        RccLayoutInput(
            roofLengthM = roofL,
            roofWidthM = roofW,
            parapetHeightM = parapetHStr.toDoubleOrNull()?.coerceIn(0.0, 4.0) ?: 1.05,
            setbackM = setbackStr.toDoubleOrNull()?.coerceIn(0.0, 4.0) ?: 0.9,
            walkwayWidthM = walkwayWidStr.toDoubleOrNull()?.coerceIn(0.4, 3.0) ?: 1.0,
            hasCentralWalkway = hasWalkway,
            latitudeDeg = latStr.toDoubleOrNull()?.coerceIn(-60.0, 60.0) ?: 23.81,
            season = season,
            sunHour = sunHour.toDouble(),
            moduleWattWp = modWpStr.toDoubleOrNull()?.coerceIn(250.0, 800.0) ?: 585.0,
            moduleLengthM = modLenStr.toDoubleOrNull()?.coerceIn(1.2, 2.8) ?: 2.278,
            moduleWidthM = modWidStr.toDoubleOrNull()?.coerceIn(0.8, 1.5) ?: 1.134,
            moduleWeightKg = modKgStr.toDoubleOrNull()?.coerceIn(12.0, 50.0) ?: 28.5,
            orientation = orientation,
            tiltDeg = tiltStr.toDoubleOrNull()?.coerceIn(0.0, 50.0) ?: 15.0,
            mountingType = mounting,
            autoShadeFreePitch = autoPitch,
            manualPitchM = manualPitchStr.toDoubleOrNull()?.coerceIn(1.0, 12.0) ?: 2.6,
            windSpeedMs = windMsStr.toDoubleOrNull()?.coerceIn(15.0, 85.0) ?: 45.0,
            slabAllowableKnPerM2 = allowKnStr.toDoubleOrNull()?.coerceIn(0.3, 5.0) ?: 1.20,
            autoExcludeHeavyShade = autoSkipHeavy,
            obstacles = obstacles
        )
    }

    val result = remember(layoutInput) { RccSolarLayoutEngine.calculate(layoutInput) }

    val monthlyInput = remember(
        roofL, roofW, parapetHStr, setbackStr, walkwayWidStr, hasWalkway, latStr,
        mounting, modWpStr, modLenStr, modWidStr, orientation, tiltStr, autoPitch, manualPitchStr, obstacles
    ) {
        layoutInput.copy(autoExcludeHeavyShade = false)
    }
    val monthlyShade = remember(monthlyInput) { RccSolarLayoutEngine.computeMonthlyShadeProfile(monthlyInput) }
    val effectiveShadePct = remember(monthlyShade, result.instantShadeLossPct) {
        if (monthlyShade.isNotEmpty()) monthlyShade.map { it.avgShadeLossPct }.average() else result.instantShadeLossPct
    }

    val sizingPlan = remember(result.systemCapacityKwp, result.totalModules, layoutInput.moduleWattWp) {
        SolarEquipmentCatalog.recommendStringAndInverterForArray(
            targetKwp = result.systemCapacityKwp,
            panelWatts = layoutInput.moduleWattWp,
            moduleCount = result.totalModules
        )
    }

    fun buildHandoffPrefill(syncJob: Boolean = true): Map<String, String> {
        val job = if (syncJob) {
            ClientJobStore.syncSizingToActiveJob(
                context = context,
                systemKwp = result.systemCapacityKwp,
                shadeLossPct = effectiveShadePct,
                panelWatts = layoutInput.moduleWattWp,
                panelModel = "${sizingPlan.panel.brand} ${sizingPlan.panel.model}",
                inverterModel = sizingPlan.inverterDisplayName,
                linkedRccLayoutName = layoutName
            )?.also { activeJob = it }
        } else {
            activeJob
        }
        return buildMap {
            put("source", "RCC Rooftop (${rFmt1(roofL)}×${rFmt1(roofW)} m)")
            put("arrayKw", rFmt1(result.systemCapacityKwp))
            put("panelWatts", rFmt0(layoutInput.moduleWattWp))
            put("moduleCount", result.totalModules.toString())
            put("shadeLossPct", rFmt1(effectiveShadePct))
            put("ns", sizingPlan.nsPerString.toString())
            put("np", sizingPlan.stringsPerInverter.toString())
            put("npTotal", sizingPlan.totalStrings.toString())
            put("modVoc", rFmt1(sizingPlan.panel.vocV))
            put("modVmp", rFmt1(sizingPlan.panel.vmpV))
            put("modIsc", rFmt1(sizingPlan.panel.iscA))
            put("modImp", rFmt1(sizingPlan.panel.impA))
            put("modPmax", rFmt0(sizingPlan.panel.pmaxW))
            put("voc", rFmt1(sizingPlan.panel.vocV))
            put("isc", rFmt1(sizingPlan.panel.iscA))
            put("betaVoc", rFmt2(sizingPlan.panel.tempCoeffVocPctPerC))
            put("gammaPmp", rFmt2(sizingPlan.panel.tempCoeffPmpPctPerC))
            put("invStart", rFmt0(sizingPlan.inverter.startupV))
            put("invMin", rFmt0(sizingPlan.inverter.mpptMinV))
            put("invMax", rFmt0(sizingPlan.inverter.mpptMaxV))
            put("invAbsMax", rFmt0(sizingPlan.inverter.maxDcInputV))
            put("invMaxI", rFmt1(sizingPlan.inverter.maxInputCurrentPerMpptA))
            put("invKw", rFmt1(sizingPlan.inverter.ratedAcKw))
            put("invModel", sizingPlan.inverterDisplayName)
            put("inverterCount", sizingPlan.inverterCount.toString())
            put("panelModel", job?.panelModel?.ifBlank { "${sizingPlan.panel.brand} ${sizingPlan.panel.model}" }
                ?: "${sizingPlan.panel.brand} ${sizingPlan.panel.model}")
            put("clientName", job?.clientName ?: layoutName)
            if (job != null) {
                put("siteLocation", job.siteLocation)
                put("city", job.siteLocation.substringBefore(",").trim())
                put("jobCode", job.jobCode)
            }
        }
    }

    LaunchedEffect(result.totalModules, result.systemCapacityKwp, result.uniformLoadKnPerM2, season, sunHour, effectiveShadePct) {
        onReportSnapshot(
            listOf(
                "RCC Roof" to "${rFmt1(roofL)}×${rFmt1(roofW)} m (${rFmt0(result.grossRoofAreaM2)} m²)",
                "Array Capacity" to "${result.totalModules} panels (${rFmt2(result.systemCapacityKwp)} kWp)",
                "Annual Avg Shade" to "${rFmt1(effectiveShadePct)}% (Instant ${rFmt1(result.instantShadeLossPct)}%)",
                "Row Pitch / Gap" to "${rFmt2(result.usedPitchM)} m / ${rFmt2(result.clearRowGapM)} m",
                "Slab Dead Load" to "${rFmt2(result.uniformLoadKnPerM2)} kN/m² (${if (result.structuralPass) "PASS" else "CHECK"})"
            ),
            "Shade evaluated for ${season.label} at ${formatHour(sunHour)}, Lat ${rFmt2(layoutInput.latitudeDeg)}°"
        )
    }

    fun startAddPreset(kind: ObstacleKind) {
        editObsId = null
        editObsKind = kind
        val count = obstacles.count { it.kind == kind } + 1
        editObsName = "${kind.label} $count"
        val defaultX = when (kind) {
            ObstacleKind.ADJACENT_BUILDING -> (roofL - kind.defaultW).coerceAtLeast(0.0)
            else -> ((roofL - kind.defaultW) * 0.5).coerceAtLeast(0.5)
        }
        val defaultY = when (kind) {
            ObstacleKind.ADJACENT_BUILDING -> (roofW - kind.defaultD).coerceAtLeast(0.0)
            else -> 1.5
        }
        editObsX = rFmt1(defaultX)
        editObsY = rFmt1(defaultY)
        editObsW = rFmt1(kind.defaultW.coerceAtMost(roofL))
        editObsD = rFmt1(kind.defaultD.coerceAtMost(roofW))
        editObsH = rFmt1(kind.defaultH)
        showObsEditor = true
    }

    fun startEditObstacle(obs: RoofObstacle) {
        editObsId = obs.id
        editObsName = obs.name
        editObsKind = obs.kind
        editObsX = rFmt1(obs.xM)
        editObsY = rFmt1(obs.yM)
        editObsW = rFmt1(obs.widthM)
        editObsD = rFmt1(obs.depthM)
        editObsH = rFmt1(obs.heightM)
        showObsEditor = true
    }

    // Panel quick presets from SolarEquipmentCatalog
    val catalogPresets = remember {
        SolarEquipmentCatalog.panels.distinctBy { it.pmaxW.toInt() }.sortedBy { it.pmaxW }.take(5)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(14.dp)
            .testTag("rcc_solar_layout_pane"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header Banner
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.primaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Default.GridOn, contentDescription = null, tint = cs.primary, modifier = Modifier.size(28.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "RCC Roof Solar Layout & Shade Designer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Panel packing, parapet & obstacle shadows, slab load & ballast BOM",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }
            }
        }

        // Active Client Job Sync Strip
        activeJob?.let { job ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("rcc_active_job_strip")
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.FolderShared, contentDescription = null, tint = cs.primary, modifier = Modifier.size(18.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${job.jobCode} · ${job.clientName}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "Folder: ${rFmt1(job.systemKwp)} kWp · Shade ${rFmt1(job.shadeLossPct)}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            buildHandoffPrefill(syncJob = true)
                            statusBanner = "Synced ${rFmt1(result.systemCapacityKwp)} kWp & ${rFmt1(effectiveShadePct)}% shade to ${job.jobCode}."
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("rcc_sync_job_btn")
                    ) {
                        Text("Sync Job", maxLines = 1)
                    }
                }
            }
        }

        // Scaled 2D RCC Roof Blueprint & Live Shadow Map
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "RCC Plan View (${rFmt1(roofL)}×${rFmt1(roofW)} m)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Sun ${formatHour(sunHour)} • Elev ${rFmt1(result.solarAngles.elevationDeg)}° • Az ${rFmt0(result.solarAngles.azimuthDeg)}°",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                val slabFill = cs.surfaceContainerHighest.copy(alpha = 0.65f)
                val slabStroke = cs.outline
                val clearColor = Color(0xFF1D4ED8)
                val partialColor = lab.warningColor
                val heavyColor = cs.error
                val obsColor = cs.onSurfaceVariant.copy(alpha = 0.85f)
                val parapetShadowColor = Color(0xFF0F172A).copy(alpha = 0.24f)
                val obsShadowColor = Color(0xFF0F172A).copy(alpha = 0.34f)
                val setbackColor = cs.primary.copy(alpha = 0.45f)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                        .background(cs.surfaceContainerLow, RoundedCornerShape(10.dp))
                        .padding(6.dp)
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("rcc_layout_canvas")
                    ) {
                        val pad = 20f
                        val availW = (size.width - pad * 2f).coerceAtLeast(10f)
                        val availH = (size.height - pad * 2f).coerceAtLeast(10f)
                        val scale = min(availW / roofL.toFloat(), availH / roofW.toFloat())
                        val drawW = roofL.toFloat() * scale
                        val drawH = roofW.toFloat() * scale
                        val ox = (size.width - drawW) / 2f
                        val oy = (size.height - drawH) / 2f

                        fun px(xm: Double): Float = ox + (xm.toFloat() * scale)
                        fun py(ym: Double): Float = oy + (ym.toFloat() * scale)

                        // Concrete slab base
                        drawRect(color = slabFill, topLeft = Offset(ox, oy), size = Size(drawW, drawH))
                        drawRect(color = slabStroke, topLeft = Offset(ox, oy), size = Size(drawW, drawH), style = Stroke(width = 3f))

                        // Subtle structural column grid (every 4m)
                        val gridColor = slabStroke.copy(alpha = 0.16f)
                        var gx = 4.0
                        while (gx < roofL) {
                            drawLine(gridColor, Offset(px(gx), oy), Offset(px(gx), oy + drawH), strokeWidth = 1f)
                            gx += 4.0
                        }
                        var gy = 4.0
                        while (gy < roofW) {
                            drawLine(gridColor, Offset(ox, py(gy)), Offset(ox + drawW, py(gy)), strokeWidth = 1f)
                            gy += 4.0
                        }

                        // Parapet setback dashed boundary
                        val sb = layoutInput.setbackM.toFloat() * scale
                        if (sb > 1f) {
                            drawRect(
                                color = setbackColor,
                                topLeft = Offset(ox + sb, oy + sb),
                                size = Size((drawW - sb * 2f).coerceAtLeast(0f), (drawH - sb * 2f).coerceAtLeast(0f)),
                                style = Stroke(width = 1.6f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f))
                            )
                        }

                        // Central O&M walkway strip
                        if (layoutInput.hasCentralWalkway) {
                            val wx0 = px((roofL - layoutInput.walkwayWidthM) / 2.0)
                            val ww = layoutInput.walkwayWidthM.toFloat() * scale
                            drawRect(
                                color = Color(0xFF10B981).copy(alpha = 0.12f),
                                topLeft = Offset(wx0, oy + sb),
                                size = Size(ww, (drawH - sb * 2f).coerceAtLeast(0f))
                            )
                        }

                        // Cast shadows (drawn beneath panels or translucent so panel shading is visible)
                        result.shadows.forEach { poly ->
                            if (poly.points.size >= 3) {
                                val path = Path().apply {
                                    moveTo(px(poly.points.first().first), py(poly.points.first().second))
                                    for (i in 1 until poly.points.size) {
                                        lineTo(px(poly.points[i].first), py(poly.points[i].second))
                                    }
                                    close()
                                }
                                drawPath(
                                    path = path,
                                    color = if (poly.isParapet) parapetShadowColor else obsShadowColor
                                )
                            }
                        }

                        // Placed PV Modules color-coded by live shade state
                        result.placedModules.forEach { m ->
                            val fill = when (m.shadeState) {
                                PanelShadeState.CLEAR -> clearColor
                                PanelShadeState.PARTIAL -> partialColor
                                PanelShadeState.HEAVY -> heavyColor
                            }
                            val mx = px(m.xM)
                            val my = py(m.yM)
                            val mw = (m.widthM.toFloat() * scale).coerceAtLeast(2f)
                            val mh = (m.depthM.toFloat() * scale).coerceAtLeast(2f)
                            drawRect(color = fill.copy(alpha = 0.88f), topLeft = Offset(mx, my), size = Size(mw, mh))
                            drawRect(color = Color.White.copy(alpha = 0.65f), topLeft = Offset(mx, my), size = Size(mw, mh), style = Stroke(width = 0.9f))
                        }

                        // Physical Obstacles on RCC roof
                        obstacles.forEach { obs ->
                            val ox0 = px(obs.xM.coerceIn(0.0, roofL))
                            val oy0 = py(obs.yM.coerceIn(0.0, roofW))
                            val ow = (obs.widthM.toFloat() * scale).coerceAtLeast(4f).coerceAtMost(ox + drawW - ox0)
                            val od = (obs.depthM.toFloat() * scale).coerceAtLeast(4f).coerceAtMost(oy + drawH - oy0)
                            val baseColor = when (obs.kind) {
                                ObstacleKind.WATER_TANK -> Color(0xFF0284C7)
                                ObstacleKind.ADJACENT_BUILDING -> Color(0xFF475569)
                                ObstacleKind.AC_CHILLER -> Color(0xFF0F766E)
                                ObstacleKind.SKYLIGHT -> Color(0xFF94A3B8)
                                ObstacleKind.STAIRHEAD -> obsColor
                            }
                            drawRect(color = baseColor, topLeft = Offset(ox0, oy0), size = Size(ow, od))
                            drawRect(color = Color.White.copy(alpha = 0.8f), topLeft = Offset(ox0, oy0), size = Size(ow, od), style = Stroke(width = 1.5f))
                        }

                        // North Arrow (top-right corner)
                        val nx = size.width - 14f
                        val ny = 22f
                        drawLine(slabStroke, Offset(nx, ny + 14f), Offset(nx, ny - 6f), strokeWidth = 2.5f)
                        val arrow = Path().apply {
                            moveTo(nx, ny - 10f)
                            lineTo(nx - 5f, ny - 1f)
                            lineTo(nx + 5f, ny - 1f)
                            close()
                        }
                        drawPath(arrow, color = heavyColor)
                    }
                }

                // Legend Row
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RccLegendDot(clearColor, "Clear (${result.clearCount})")
                    RccLegendDot(partialColor, "Partial (${result.partialShadeCount})")
                    RccLegendDot(heavyColor, "Heavy (${result.heavyShadeCount})")
                    RccLegendDot(Color(0xFF0F172A).copy(alpha = 0.45f), "Cast Shadow")
                    RccLegendDot(Color(0xFF10B981).copy(alpha = 0.65f), "Walkway")
                    Text("↑ N", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = cs.error)
                }

                // Season Chips + Sun Hour Slider
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShadeSeason.entries.forEach { s ->
                        FilterChip(
                            selected = season == s,
                            onClick = { seasonName = s.name },
                            label = { Text(s.shortLabel, maxLines = 1) },
                            modifier = Modifier.testTag("rcc_season_${s.name.lowercase()}")
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sun Time Sweep (07:00 – 17:00)", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    Text(formatHour(sunHour), style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
                }
                Slider(
                    value = sunHour,
                    onValueChange = { sunHour = it },
                    valueRange = 7f..17f,
                    steps = 19,
                    modifier = Modifier.fillMaxWidth().testTag("rcc_sun_hour_slider")
                )
            }
        }

        // Save / Load Layouts & Export Branded PDF Action Row
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showSaveEditor = !showSaveEditor },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_save_layout_btn")
            ) {
                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showSavedBar = !showSavedBar },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1.05f).minimumInteractiveComponentSize().testTag("rcc_saved_layouts_toggle_btn")
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Saved (${savedLayouts.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    val branding = CompanyBrandingStore.load(context)
                    val logo = CompanyBrandingStore.loadLogoBitmap(context, branding)
                    runCatching {
                        val file = RccLayoutPdfExporter.exportPdfToFile(
                            context = context,
                            layoutName = layoutName,
                            input = layoutInput,
                            result = result,
                            monthlyProfile = monthlyShade,
                            branding = branding,
                            logoBitmap = logo
                        )
                        statusBanner = "Saved PDF: ${file.name}"
                        RccLayoutPdfExporter.sharePdf(
                            context = context,
                            file = file,
                            subject = "RCC Solar Layout - $layoutName"
                        )
                    }.onFailure { err ->
                        statusBanner = "PDF export failed: ${err.message ?: "error"}"
                    }
                },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                modifier = Modifier.weight(1.25f).minimumInteractiveComponentSize().testTag("rcc_export_pdf_btn")
            ) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Export PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        if (showSaveEditor) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("rcc_save_layout_card")
            ) {
                Row(
                    Modifier.padding(10.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = layoutName,
                        onValueChange = { layoutName = it },
                        label = { Text("Layout Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("rcc_layout_name_input")
                    )
                    Button(
                        onClick = {
                            RccLayoutPdfExporter.saveLayout(context, layoutName, layoutInput, result)
                                .onSuccess {
                                    savedLayouts = RccLayoutPdfExporter.loadLayouts(context)
                                    showSaveEditor = false
                                    statusBanner = "Saved layout \"${it.name}\"."
                                }
                                .onFailure { err ->
                                    statusBanner = "Save failed: ${err.message}"
                                }
                        },
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("rcc_confirm_save_layout_btn")
                    ) { Text("Save") }
                }
            }
        }

        if (showSavedBar) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = cs.surface,
                border = BorderStroke(1.dp, cs.outlineVariant),
                modifier = Modifier.fillMaxWidth().testTag("rcc_saved_layouts_card")
            ) {
                val dateFmt = remember { SimpleDateFormat("dd MMM", Locale.US) }
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Saved RCC Layouts", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (savedLayouts.isEmpty()) {
                        Text("No saved layouts yet. Tap Save to store this roof design.", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    } else {
                        savedLayouts.forEach { s ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = cs.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp).fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(s.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${rFmt1(s.input.roofLengthM)}×${rFmt1(s.input.roofWidthM)}m · ${rFmt2(s.systemCapacityKwp)} kWp (${s.moduleCount} pcs) · ${dateFmt.format(Date(s.savedAtMs))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            val inp = s.input
                                            layoutName = s.name
                                            roofLenStr = rFmt1(inp.roofLengthM)
                                            roofWidStr = rFmt1(inp.roofWidthM)
                                            parapetHStr = rFmt2(inp.parapetHeightM)
                                            setbackStr = rFmt2(inp.setbackM)
                                            walkwayWidStr = rFmt1(inp.walkwayWidthM)
                                            hasWalkway = inp.hasCentralWalkway
                                            latStr = rFmt2(inp.latitudeDeg)
                                            windMsStr = rFmt0(inp.windSpeedMs)
                                            allowKnStr = rFmt2(inp.slabAllowableKnPerM2)
                                            mountingName = inp.mountingType.name
                                            modWpStr = rFmt0(inp.moduleWattWp)
                                            modLenStr = String.format(Locale.US, "%.3f", inp.moduleLengthM)
                                            modWidStr = String.format(Locale.US, "%.3f", inp.moduleWidthM)
                                            modKgStr = rFmt1(inp.moduleWeightKg)
                                            orientationName = inp.orientation.name
                                            tiltStr = rFmt1(inp.tiltDeg)
                                            autoPitch = inp.autoShadeFreePitch
                                            manualPitchStr = rFmt2(inp.manualPitchM)
                                            autoSkipHeavy = inp.autoExcludeHeavyShade
                                            obstacles = inp.obstacles
                                            seasonName = inp.season.name
                                            sunHour = inp.sunHour.toFloat()
                                            showSavedBar = false
                                            statusBanner = "Loaded \"${s.name}\"."
                                        }
                                    ) { Text("Load") }
                                    IconButton(
                                        onClick = { savedLayouts = RccLayoutPdfExporter.deleteLayout(context, s.id) }
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete ${s.name}", tint = cs.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (statusBanner.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = cs.primaryContainer.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth().testTag("rcc_status_banner")
            ) {
                Text(statusBanner, style = MaterialTheme.typography.labelSmall, color = cs.primary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
            }
        }

        // Live KPI Summary Strip
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surfaceContainerLow,
            border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth().testTag("rcc_summary_card")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RccKpiTile("Array Capacity", "${rFmt2(result.systemCapacityKwp)} kWp", "${result.totalModules} panels (${result.rowCount} rows)", cs.primary, Modifier.weight(1f))
                    RccKpiTile("Est. Annual Yield", "${rFmt1(result.annualYieldMwh)} MWh", "${rFmt0(result.dailyYieldKwh)} kWh/day", lab.logicHigh, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RccKpiTile(
                        "Row Pitch / Gap",
                        "${rFmt2(result.usedPitchM)} m",
                        "Gap ${rFmt2(result.clearRowGapM)}m · GCR ${rFmt0(result.gcrPct)}%",
                        cs.onSurface,
                        Modifier.weight(1f)
                    )
                    RccKpiTile(
                        "Shade Impact",
                        "${rFmt1(result.instantShadeLossPct)}%",
                        if (result.skippedShadeCount > 0) "${result.skippedShadeCount} auto-skipped" else "${result.heavyShadeCount} heavy shade",
                        if (result.instantShadeLossPct > 12.0) cs.error else lab.warningColor,
                        Modifier.weight(1f)
                    )
                }
                // Structural Load Verdict Strip
                val structColor = if (result.structuralPass) lab.logicHigh else cs.error
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = structColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, structColor.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth().testTag("rcc_structural_verdict")
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            if (result.structuralPass) Icons.Default.VerifiedUser else Icons.Default.Warning,
                            contentDescription = null,
                            tint = structColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                "RCC Slab Load: ${rFmt2(result.uniformLoadKnPerM2)} kN/m² (${rFmt1(result.uniformLoadKgPerM2)} kg/m²) • Wind Uplift ${rFmt1(result.windUpliftKn)} kN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = structColor
                            )
                            Text(result.structuralNote, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                        }
                    }
                }
                // Live Inverter & String Sizing Auto-Handoff Strip
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = cs.primaryContainer.copy(alpha = 0.28f),
                    border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("rcc_live_string_strip")
                ) {
                    Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "Live Inverter & String Match: ${sizingPlan.inverterDisplayName} (${rFmt1(sizingPlan.totalAcKw)} kW AC, DC/AC ${rFmt2(sizingPlan.dcAcRatio)})",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cs.primary
                        )
                        Text(
                            "${sizingPlan.nsPerString}S × ${sizingPlan.totalStrings}P (${sizingPlan.stringsPerInverter}/inv) • Voc(5°C) ${rFmt0(sizingPlan.stringVocColdV)}V • AC ${sizingPlan.acBreakerType} ${sizingPlan.recommendedAcBreakerA}A (${rFmt1(sizingPlan.acRatedCurrentA)}A)",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = cs.onSurfaceVariant
                        )
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    onHandoffToLab("mppt_lab", buildHandoffPrefill(syncJob = true))
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("rcc_quick_mppt_btn")
                            ) {
                                Text("MPPT & Strings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    onHandoffToLab("dc_combiner_spd_lab", buildHandoffPrefill(syncJob = true))
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("rcc_quick_combiner_btn")
                            ) {
                                Text("DC Combiner", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            FilledTonalButton(
                                onClick = {
                                    val is3p = sizingPlan.isThreePhaseAc
                                    onHandoffToLab(
                                        "motor_vfd_cable_lab",
                                        buildHandoffPrefill(syncJob = true) + mapOf(
                                            "tab" to "CABLE",
                                            "totalAcKw" to rFmt1(sizingPlan.totalAcKw),
                                            "isThreePhase" to is3p.toString(),
                                            "voltageV" to if (is3p) "400" else "230",
                                            "currentA" to rFmt1(sizingPlan.acRatedCurrentA),
                                            "pf" to "0.99"
                                        )
                                    )
                                },
                                modifier = Modifier.minimumInteractiveComponentSize().testTag("rcc_quick_ac_cable_btn")
                            ) {
                                Text("AC Breaker & Cable", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }

        // Annual 12-Month Shade Loss Bar Chart
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = cs.surface,
            border = BorderStroke(1.dp, cs.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("rcc_monthly_shade_chart")
        ) {
            val peakMonth = monthlyShade.maxByOrNull { it.avgShadeLossPct }
            val avgAnnualShade = monthlyShade.map { it.avgShadeLossPct }.average()
            val goodColor = lab.logicHigh
            val warnColor = lab.warningColor
            val critColor = cs.error
            val axisColor = cs.outlineVariant
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        "Annual 12-Month Shade Loss (%)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Avg ${rFmt1(avgAnnualShade)}% • Peak ${peakMonth?.monthLabel ?: "Dec"} (${rFmt1(peakMonth?.avgShadeLossPct ?: 0.0)}%)",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = cs.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(Modifier.fillMaxWidth().height(112.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        if (monthlyShade.isNotEmpty()) {
                            val maxLoss = (monthlyShade.maxOfOrNull { it.avgShadeLossPct } ?: 10.0).coerceAtLeast(10.0)
                            val bottomPad = 14f
                            val topPad = 8f
                            val plotH = (size.height - bottomPad - topPad).coerceAtLeast(20f)
                            val slotW = size.width / monthlyShade.size
                            val barW = slotW * 0.62f
                            drawLine(
                                color = axisColor,
                                start = Offset(0f, size.height - bottomPad),
                                end = Offset(size.width, size.height - bottomPad),
                                strokeWidth = 2f
                            )
                            monthlyShade.forEachIndexed { idx, pt ->
                                val bh = ((pt.avgShadeLossPct / maxLoss) * plotH).toFloat().coerceAtLeast(3f)
                                val bx = idx * slotW + (slotW - barW) / 2f
                                val color = when {
                                    pt.avgShadeLossPct >= 15.0 -> critColor
                                    pt.avgShadeLossPct >= 7.0 -> warnColor
                                    else -> goodColor
                                }
                                drawRect(
                                    color = color,
                                    topLeft = Offset(bx, size.height - bottomPad - bh),
                                    size = Size(barW, bh)
                                )
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    monthlyShade.forEach { pt ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            Text(
                                "${rFmt0(pt.avgShadeLossPct)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = cs.onSurface,
                                maxLines = 1
                            )
                            Text(
                                pt.monthLabel.take(1),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Design Tabs
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("rcc_tab_row"),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RccDesignTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { activeTabName = tab.name },
                    label = { Text(tab.label, maxLines = 1) },
                    modifier = Modifier.testTag("rcc_tab_${tab.name.lowercase()}")
                )
            }
        }

        // Tab Body
        when (activeTab) {
            RccDesignTab.ROOF_RCC -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("RCC Building Dimensions & Structure", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RccNumField("Roof Length E–W (m)", roofLenStr, { roofLenStr = it }, Modifier.weight(1f).testTag("rcc_length_input"))
                            RccNumField("Roof Width N–S (m)", roofWidStr, { roofWidStr = it }, Modifier.weight(1f).testTag("rcc_width_input"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RccNumField("Parapet Height (m)", parapetHStr, { parapetHStr = it }, Modifier.weight(1f).testTag("rcc_parapet_input"))
                            RccNumField("Edge Setback (m)", setbackStr, { setbackStr = it }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RccNumField("Latitude (°N)", latStr, { latStr = it }, Modifier.weight(1f))
                            RccNumField("Wind Speed (m/s)", windMsStr, { windMsStr = it }, Modifier.weight(1f))
                            RccNumField("Allow (kN/m²)", allowKnStr, { allowKnStr = it }, Modifier.weight(1f))
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Central O&M Walkway", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Reserves cleaning & inspection corridor across E–W center", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Switch(checked = hasWalkway, onCheckedChange = { hasWalkway = it }, modifier = Modifier.testTag("rcc_walkway_toggle"))
                        }
                        if (hasWalkway) {
                            RccNumField("Walkway Width (m)", walkwayWidStr, { walkwayWidStr = it }, Modifier.fillMaxWidth())
                        }
                        Text("RCC Mounting System", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RccMountingType.entries.forEach { m ->
                                FilterChip(
                                    selected = mounting == m,
                                    onClick = { mountingName = m.name },
                                    label = { Text(m.label, maxLines = 1) },
                                    modifier = Modifier.testTag("rcc_mount_${m.name.lowercase()}")
                                )
                            }
                        }
                        Text(mounting.note, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                    }
                }
            }

            RccDesignTab.PV_PITCH -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("PV Module Presets (from Catalog)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            catalogPresets.forEach { p ->
                                FilterChip(
                                    selected = modWpStr == p.pmaxW.toInt().toString(),
                                    onClick = {
                                        modWpStr = p.pmaxW.toInt().toString()
                                        modKgStr = rFmt1(p.weightKg)
                                        val dims = p.dimensionsMm.split("×", "x", "*").mapNotNull { it.trim().toDoubleOrNull() }
                                        if (dims.size >= 2) {
                                            val l = dims[0] / 1000.0
                                            val w = dims[1] / 1000.0
                                            modLenStr = String.format(Locale.US, "%.3f", maxOf(l, w))
                                            modWidStr = String.format(Locale.US, "%.3f", minOf(l, w))
                                        }
                                    },
                                    label = { Text("${p.brand.substringBefore(' ')} ${p.pmaxW.toInt()}W", maxLines = 1) }
                                )
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RccNumField("Rating (Wp)", modWpStr, { modWpStr = it }, Modifier.weight(1f))
                            RccNumField("Weight (kg)", modKgStr, { modKgStr = it }, Modifier.weight(1f))
                            RccNumField("Tilt (°)", tiltStr, { tiltStr = it }, Modifier.weight(1f).testTag("rcc_tilt_input"))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            RccNumField("Length (m)", modLenStr, { modLenStr = it }, Modifier.weight(1f))
                            RccNumField("Width (m)", modWidStr, { modWidStr = it }, Modifier.weight(1f))
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PanelOrientation.entries.forEach { o ->
                                FilterChip(
                                    selected = orientation == o,
                                    onClick = { orientationName = o.name },
                                    label = { Text(o.label, maxLines = 1) },
                                    modifier = Modifier.testTag("rcc_orient_${o.name.lowercase()}")
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Auto Shade-Free Pitch (Dec 21)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Recommended: ${rFmt2(result.recommendedPitchM)} m for 09:00–15:00 shade clearance", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Switch(checked = autoPitch, onCheckedChange = { autoPitch = it }, modifier = Modifier.testTag("rcc_auto_pitch_toggle"))
                        }
                        if (!autoPitch) {
                            RccNumField("Manual Row Pitch (m)", manualPitchStr, { manualPitchStr = it }, Modifier.fillMaxWidth())
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Auto-Skip Heavily Shaded Panels", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text("Removes panels with ≥40% shadow coverage at current sun time", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                            Switch(checked = autoSkipHeavy, onCheckedChange = { autoSkipHeavy = it }, modifier = Modifier.testTag("rcc_skip_shaded_toggle"))
                        }
                    }
                }
            }

            RccDesignTab.OBSTACLES -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Add Roof Obstacles & External Shade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ObstacleKind.entries.forEach { kind ->
                                AssistChip(
                                    onClick = { startAddPreset(kind) },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(kind.label, maxLines = 1) },
                                    modifier = Modifier.testTag("rcc_add_obs_${kind.name.lowercase()}")
                                )
                            }
                        }

                        if (showObsEditor) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceContainerLow,
                                border = BorderStroke(1.dp, cs.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth().testTag("rcc_obs_editor_card")
                            ) {
                                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        if (editObsId == null) "New ${editObsKind.label}" else "Edit ${editObsName}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    OutlinedTextField(
                                        value = editObsName,
                                        onValueChange = { editObsName = it },
                                        label = { Text("Obstacle Name") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("rcc_obs_name_input")
                                    )
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RccNumField("X East (m)", editObsX, { editObsX = it }, Modifier.weight(1f))
                                        RccNumField("Y South (m)", editObsY, { editObsY = it }, Modifier.weight(1f))
                                        RccNumField("Height (m)", editObsH, { editObsH = it }, Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        RccNumField("Width E–W (m)", editObsW, { editObsW = it }, Modifier.weight(1f))
                                        RccNumField("Depth N–S (m)", editObsD, { editObsD = it }, Modifier.weight(1f))
                                    }
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                        TextButton(onClick = { showObsEditor = false }) { Text("Cancel") }
                                        Spacer(Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                val rec = RoofObstacle(
                                                    id = editObsId ?: "obs_${UUID.randomUUID().toString().take(6)}",
                                                    name = editObsName.trim().ifBlank { editObsKind.label },
                                                    kind = editObsKind,
                                                    xM = (editObsX.toDoubleOrNull() ?: 1.0).coerceIn(0.0, roofL),
                                                    yM = (editObsY.toDoubleOrNull() ?: 1.0).coerceIn(0.0, roofW),
                                                    widthM = (editObsW.toDoubleOrNull() ?: 2.0).coerceIn(0.4, roofL),
                                                    depthM = (editObsD.toDoubleOrNull() ?: 2.0).coerceIn(0.4, roofW),
                                                    heightM = (editObsH.toDoubleOrNull() ?: 2.5).coerceIn(0.2, 60.0)
                                                )
                                                obstacles = if (editObsId == null) obstacles + rec
                                                else obstacles.map { if (it.id == editObsId) rec else it }
                                                showObsEditor = false
                                            },
                                            modifier = Modifier.testTag("rcc_obs_save_btn")
                                        ) {
                                            Text("Save Obstacle")
                                        }
                                    }
                                }
                            }
                        }

                        if (obstacles.isEmpty()) {
                            Text("No obstacles defined. Add water tanks, stairheads, AC units, or tall neighboring buildings above.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        } else {
                            obstacles.forEach { obs ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = cs.surfaceContainerLow,
                                    border = BorderStroke(1.dp, cs.outlineVariant),
                                    modifier = Modifier.fillMaxWidth().testTag("rcc_obs_row_${obs.id}")
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp).fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(obs.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${obs.kind.label} • (${rFmt1(obs.xM)}, ${rFmt1(obs.yM)}) • ${rFmt1(obs.widthM)}×${rFmt1(obs.depthM)}×${rFmt1(obs.heightM)}m H",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = cs.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { startEditObstacle(obs) }) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit ${obs.name}", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { obstacles = obstacles.filterNot { it.id == obs.id } }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Remove ${obs.name}", tint = cs.error, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            RccDesignTab.BOM_SPEC -> {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = cs.surface,
                    border = BorderStroke(1.dp, cs.outlineVariant),
                    modifier = Modifier.fillMaxWidth().testTag("rcc_bom_card")
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("RCC Mounting & Preliminary BOQ Estimate", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SpecKeyValueTable(
                            rows = listOf(
                                "Gross / Usable Roof Area" to "${rFmt0(result.grossRoofAreaM2)} m² / ${rFmt0(result.usableRoofAreaM2)} m²",
                                "PV Modules (${rFmt0(layoutInput.moduleWattWp)} Wp)" to "${result.bom.moduleCount} pcs (${rFmt2(result.systemCapacityKwp)} kWp)",
                                "Orientation / Tilt" to "${orientation.label} @ ${rFmt1(layoutInput.tiltDeg)}°",
                                "Row Pitch / Clear Gap" to "${rFmt2(result.usedPitchM)} m / ${rFmt2(result.clearRowGapM)} m",
                                "Suggested Inverter Size" to "${rFmt1(result.bom.suggestedInverterKw)} kW AC (DC/AC ~1.15)",
                                "Mounting System" to mounting.label,
                                "Aluminium Mounting Rails" to "${rFmt1(result.bom.aluminiumRailMeters)} m",
                                "Mid / End Clamps" to "${result.bom.midClamps} / ${result.bom.endClamps} pcs",
                                "Ballast Blocks (18 kg ea)" to if (mounting == RccMountingType.BALLAST) "${result.bom.ballastBlocks} blocks (${rFmt0(result.bom.ballastWeightKg)} kg)" else "Not required",
                                "Chemical Anchor Bolts" to if (mounting != RccMountingType.BALLAST) "${result.bom.anchorBolts} bolts" else "Not required",
                                "Panel + Struct + Ballast" to "${rFmt0(result.totalDeadLoadKg)} kg (${rFmt2(result.uniformLoadKnPerM2)} kN/m²)"
                            )
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onHandoffToLab(
                                        "solar_boq_tender_lab",
                                        buildHandoffPrefill(syncJob = true)
                                    )
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_boq_btn")
                            ) {
                                Text("Tender BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Button(
                                onClick = {
                                    onHandoffToLab(
                                        "solar_roi_lab",
                                        buildHandoffPrefill(syncJob = true)
                                    )
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_roi_btn")
                            ) {
                                Text("Send to ROI", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    onHandoffToLab(
                                        "solar_boq_lab",
                                        buildHandoffPrefill(syncJob = true)
                                    )
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_proposal_boq_btn")
                            ) {
                                Text("Proposal BOQ", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    val summary = buildString {
                                        appendLine("RCC Roof Solar Layout Summary")
                                        appendLine("Roof: ${rFmt1(roofL)} x ${rFmt1(roofW)} m (${rFmt0(result.grossRoofAreaM2)} m²)")
                                        appendLine("Modules: ${result.totalModules} x ${rFmt0(layoutInput.moduleWattWp)} Wp = ${rFmt2(result.systemCapacityKwp)} kWp")
                                        appendLine("Avg Shade Loss: ${rFmt1(effectiveShadePct)}% (Clear/Partial/Heavy: ${result.clearCount}/${result.partialShadeCount}/${result.heavyShadeCount})")
                                        appendLine("Pitch: ${rFmt2(result.usedPitchM)} m | Gap: ${rFmt2(result.clearRowGapM)} m | GCR: ${rFmt0(result.gcrPct)}%")
                                        appendLine("Load: ${rFmt2(result.uniformLoadKnPerM2)} kN/m² (${if (result.structuralPass) "PASS" else "CHECK"})")
                                        appendLine("Mounting: ${mounting.label} | Rails: ${rFmt1(result.bom.aluminiumRailMeters)} m | Ballast: ${result.bom.ballastBlocks} blocks")
                                    }
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("RCC Solar Layout", summary))
                                    statusBanner = "Layout engineering summary copied to clipboard."
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_copy_spec_btn")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy Spec", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    onHandoffToLab("mppt_lab", buildHandoffPrefill(syncJob = true))
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_mppt_btn")
                            ) { Text("String & Inverter", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            FilledTonalButton(
                                onClick = {
                                    onHandoffToLab("dc_combiner_spd_lab", buildHandoffPrefill(syncJob = true))
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_combiner_btn")
                            ) { Text("DC Combiner", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = {
                                    val is3p = sizingPlan.isThreePhaseAc
                                    onHandoffToLab(
                                        "motor_vfd_cable_lab",
                                        buildHandoffPrefill(syncJob = true) + mapOf(
                                            "tab" to "CABLE",
                                            "totalAcKw" to rFmt1(sizingPlan.totalAcKw),
                                            "isThreePhase" to is3p.toString(),
                                            "voltageV" to if (is3p) "400" else "230",
                                            "currentA" to rFmt1(sizingPlan.acRatedCurrentA),
                                            "pf" to "0.99"
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_ac_cable_btn")
                            ) { Text("AC Breaker & Cable", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            OutlinedButton(
                                onClick = {
                                    onHandoffToLab(
                                        "substation_protection_lab",
                                        buildHandoffPrefill(syncJob = true) + mapOf(
                                            "solarKwp" to rFmt1(result.systemCapacityKwp)
                                        )
                                    )
                                },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("rcc_send_substation_btn")
                            ) { Text("Substation & SLD", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onHandoffToLab("solar_3d_rooftop_lab", emptyMap()) },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) { Text("3D Heatmap", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            OutlinedButton(
                                onClick = { onHandoffToLab("solar_datasheet_lab", emptyMap()) },
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) { Text("Datasheets", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        }
                        if (statusBanner.isNotBlank()) {
                            Text(statusBanner, style = MaterialTheme.typography.labelSmall, color = cs.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RccNumField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = modifier
    )
}

@Composable
private fun RccKpiTile(
    label: String,
    value: String,
    sub: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                value,
                style = MaterialTheme.typography.titleSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(sub, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun RccLegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun formatHour(hour: Float): String {
    val h = hour.toInt().coerceIn(0, 23)
    val m = ((hour - h) * 60f).toInt().coerceIn(0, 59)
    return String.format(Locale.US, "%02d:%02d", h, m)
}

private fun rFmt0(v: Double): String = String.format(Locale.US, "%.0f", v)
private fun rFmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
private fun rFmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
