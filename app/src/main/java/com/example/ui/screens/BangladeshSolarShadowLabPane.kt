package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Warning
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
import com.example.domain.calculators.BangladeshSolarEngine
import com.example.domain.calculators.BangladeshSolarEngine.BdSolarTab
import com.example.domain.reference.OpenMeteoWeatherClient
import com.example.domain.reference.OpenMeteoWeatherClient.FetchState
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLabColors
import kotlinx.coroutines.launch

private const val BD_SOLAR_LAB_KEY = "bd_solar_shadow_lab"

@Composable
fun BangladeshSolarShadowLabPane(
    savedPresets: List<SavedLabPreset> = emptyList(),
    onSavePreset: (labKey: String, label: String, summary: String, data: String) -> Unit = { _, _, _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit = { _, _ -> },
    initialPrefill: Map<String, String> = emptyMap(),
    onHandoffToLab: (targetLabId: String, prefill: Map<String, String>) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(BdSolarTab.SHADOW.name) }
    var cityId by rememberSaveable { mutableStateOf("dhaka") }
    var selectedMonth by rememberSaveable { mutableStateOf(12) }
    var selectedHour by rememberSaveable { mutableStateOf(10.0f) }
    var obsHeight by rememberSaveable { mutableStateOf("9.0") }
    var obsDist by rememberSaveable { mutableStateOf("14.0") }
    var obsBearing by rememberSaveable { mutableStateOf("145") }
    var obsWidth by rememberSaveable { mutableStateOf("30") }
    var weatherState by remember { mutableStateOf<FetchState>(FetchState.Idle) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(initialPrefill) {
        val hintTab = initialPrefill["tab"]
        if (hintTab != null && BdSolarTab.entries.any { it.name == hintTab }) tabName = hintTab
        val hintCity = initialPrefill["city"]
        if (hintCity != null && BangladeshSolarEngine.cities.any { it.id == hintCity }) cityId = hintCity
    }

    val city = BangladeshSolarEngine.cities.firstOrNull { it.id == cityId } ?: BangladeshSolarEngine.cities.first()
    val activeTab = BdSolarTab.entries.firstOrNull { it.name == tabName } ?: BdSolarTab.SHADOW
    val dayOfYear = BangladeshSolarEngine.dayOfYearForMonth(selectedMonth, 15)

    val shadowResult = remember(city, dayOfYear, selectedHour, obsHeight, obsDist, obsBearing, obsWidth) {
        BangladeshSolarEngine.analyzeShadow(
            city = city,
            dayOfYear = dayOfYear,
            selectedHourBst = selectedHour.toDouble(),
            obstacleHeightM = obsHeight.toDoubleOrNull() ?: 0.0,
            obstacleDistanceM = obsDist.toDoubleOrNull() ?: 10.0,
            obstacleBearingDeg = obsBearing.toDoubleOrNull() ?: 180.0,
            obstacleWidthDeg = obsWidth.toDoubleOrNull() ?: 30.0
        )
    }

    val calendarRows = remember(city) { BangladeshSolarEngine.buildAnnualCalendar(city, 80.0) }
    val labPresets = remember(savedPresets) { savedPresets.filter { it.labKey == BD_SOLAR_LAB_KEY } }

    fun fetchWeather() {
        weatherState = FetchState.Loading
        scope.launch {
            val res = OpenMeteoWeatherClient.fetchBangladeshWeather(city.name, city.lat, city.lon)
            weatherState = res.fold(
                onSuccess = { FetchState.Loaded(it) },
                onFailure = { FetchState.Error(it.message ?: "Unable to reach Open-Meteo weather API.") }
            )
        }
    }

    // Clear stale city weather when switching cities
    LaunchedEffect(city.id) {
        if (weatherState is FetchState.Loaded && (weatherState as FetchState.Loaded).data.cityName != city.name) {
            weatherState = FetchState.Idle
        }
    }

    Column(
        modifier = modifier.fillMaxSize().testTag("bd_solar_shadow_lab_pane"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // City Strip
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BangladeshSolarEngine.cities.forEach { c ->
                FilterChip(
                    selected = c.id == city.id,
                    onClick = { cityId = c.id },
                    label = { Text(c.name, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("bd_city_${c.id}")
                )
            }
        }

        // Feature Tabs
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BdSolarTab.entries.forEach { tab ->
                FilterChip(
                    selected = activeTab == tab,
                    onClick = { tabName = tab.name },
                    label = { Text(tab.label, maxLines = 1, softWrap = false) },
                    modifier = Modifier.testTag("bd_tab_${tab.name.lowercase()}")
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (activeTab) {
                BdSolarTab.SHADOW -> ShadowSubPane(
                    result = shadowResult,
                    selectedMonth = selectedMonth,
                    onSelectMonth = { selectedMonth = it },
                    selectedHour = selectedHour,
                    onSelectHour = { selectedHour = it },
                    obsHeight = obsHeight, onObsHeight = { obsHeight = it },
                    obsDist = obsDist, onObsDist = { obsDist = it },
                    obsBearing = obsBearing, onObsBearing = { obsBearing = it },
                    obsWidth = obsWidth, onObsWidth = { obsWidth = it },
                    savedPresets = labPresets,
                    onSavePreset = onSavePreset,
                    onDeletePreset = onDeletePreset,
                    onApplyPreset = { p ->
                        val parts = p.data.split("|")
                        if (parts.size >= 6) {
                            cityId = parts[1]; obsHeight = parts[2]; obsDist = parts[3]; obsBearing = parts[4]; obsWidth = parts[5]
                        }
                    },
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                BdSolarTab.SUN_PATH -> SunPathRowSubPane(
                    city = city,
                    shadowResult = shadowResult,
                    obsHeight = obsHeight.toDoubleOrNull() ?: 0.0,
                    obsDist = obsDist.toDoubleOrNull() ?: 10.0,
                    obsBearing = obsBearing.toDoubleOrNull() ?: 180.0,
                    obsWidth = obsWidth.toDoubleOrNull() ?: 30.0,
                    onReportSnapshot = onReportSnapshot
                )
                BdSolarTab.CALENDAR -> SolarCalendarSubPane(
                    city = city,
                    rows = calendarRows,
                    selectedMonth = selectedMonth,
                    onSelectMonth = { selectedMonth = it },
                    onReportSnapshot = onReportSnapshot,
                    onHandoffToLab = onHandoffToLab
                )
                BdSolarTab.WEATHER -> LiveWeatherSubPane(
                    city = city,
                    calendarRows = calendarRows,
                    selectedMonth = selectedMonth,
                    weatherState = weatherState,
                    onFetch = ::fetchWeather,
                    onReportSnapshot = onReportSnapshot
                )
            }
        }
    }
}

@Composable
private fun ShadowSubPane(
    result: BangladeshSolarEngine.ShadowAnalysisResult,
    selectedMonth: Int, onSelectMonth: (Int) -> Unit,
    selectedHour: Float, onSelectHour: (Float) -> Unit,
    obsHeight: String, onObsHeight: (String) -> Unit,
    obsDist: String, onObsDist: (String) -> Unit,
    obsBearing: String, onObsBearing: (String) -> Unit,
    obsWidth: String, onObsWidth: (String) -> Unit,
    savedPresets: List<SavedLabPreset>,
    onSavePreset: (String, String, String, String) -> Unit,
    onDeletePreset: (String) -> Unit,
    onApplyPreset: (SavedLabPreset) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val lab = LocalLabColors.current
    val context = LocalContext.current
    var showSave by remember { mutableStateOf(false) }
    var saveName by remember { mutableStateOf("") }

    LaunchedEffect(result) {
        onReportSnapshot(
            listOf(
                "Location" to "${result.city.name} (${result.city.lat}°N, ${result.city.lon}°E)",
                "Sun Pos (${BangladeshSolarEngine.formatHourBst(result.selectedHourBst)})" to "El ${fmt(result.currentPos.elevationDeg, 1)}° · Az ${fmt(result.currentPos.azimuthDeg, 0)}°",
                "Shadow Length" to "${fmt(result.currentShadowLengthM, 1)} m (${BangladeshSolarEngine.bearingToCompass(result.currentShadowBearingDeg)})",
                "Annual Shade Loss" to "${fmt(result.estimatedAnnualShadeLossPct, 1)}%",
                "Dec 21 Shaded" to "${fmt(result.shadedHoursWinterSolstice, 2)} h/day"
            ),
            "S = H / tan(α) | BST = UTC+6 (LSTM = 90°E)"
        )
    }

    if (savedPresets.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            savedPresets.forEach { p ->
                InputChip(
                    selected = false,
                    onClick = { onApplyPreset(p) },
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

    // Status Card
    val statusColor = when {
        result.hitsArrayNow -> lab.faultColor
        result.estimatedAnnualShadeLossPct >= 5.0 -> lab.warningColor
        else -> lab.logicHigh
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = statusColor.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().testTag("bd_shadow_result_card")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${result.city.name} · ${BangladeshSolarEngine.monthNames[selectedMonth - 1]} 15 @ ${BangladeshSolarEngine.formatHourBst(selectedHour.toDouble())} BST", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    if (result.hitsArrayNow) "SHADED" else "CLEAR",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BdMetric("Sun Elevation", "${fmt(result.currentPos.elevationDeg, 1)}°", "Noon ${fmt(result.noonElevationDeg, 1)}°", Modifier.weight(1f))
                BdMetric("Shadow Len", "${fmt(result.currentShadowLengthM, 1)} m", "Cast ${BangladeshSolarEngine.bearingToCompass(result.currentShadowBearingDeg)}", Modifier.weight(1f), accent = statusColor)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BdMetric("Annual Loss", "${fmt(result.estimatedAnnualShadeLossPct, 1)}%", "Dec 21: ${fmt(result.shadedHoursWinterSolstice, 1)} h", Modifier.weight(1f))
                BdMetric("Sunrise / Set", "${BangladeshSolarEngine.formatHourBst(result.sunriseHourBst)}–${BangladeshSolarEngine.formatHourBst(result.sunsetHourBst)}", "Day ${fmt(result.dayLengthHours, 1)} h", Modifier.weight(1f))
            }
            Text(result.advice, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    // Hour & Month Controls
    BdCard("Date & Time of Day (BST UTC+6)") {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            BangladeshSolarEngine.monthNames.forEachIndexed { idx, name ->
                val m = idx + 1
                FilterChip(
                    selected = selectedMonth == m,
                    onClick = { onSelectMonth(m) },
                    label = { Text(name, maxLines = 1) },
                    modifier = Modifier.testTag("bd_month_$m")
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Time (BST)", style = MaterialTheme.typography.labelMedium)
            Text(BangladeshSolarEngine.formatHourBst(selectedHour.toDouble()), fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold)
        }
        Slider(value = selectedHour, onValueChange = onSelectHour, valueRange = 5.5f..18.5f, modifier = Modifier.fillMaxWidth().testTag("bd_hour_slider"))
    }

    ShadowFootprintCanvas(result, obsDist.toDoubleOrNull() ?: 10.0, obsBearing.toDoubleOrNull() ?: 180.0)

    BdCard("Obstacle Geometry (Relative to PV Array)") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = obsHeight, onValueChange = onObsHeight, label = { Text("Height H (m)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(value = obsDist, onValueChange = onObsDist, label = { Text("Distance D (m)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = obsBearing, onValueChange = onObsBearing, label = { Text("Bearing (°)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(value = obsWidth, onValueChange = onObsWidth, label = { Text("Width Arc (°)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("East" to "95", "SE Tree" to "145", "South Bldg" to "180", "SW Tank" to "215", "West" to "265").forEach { (lbl, deg) ->
                AssistChip(onClick = { onObsBearing(deg) }, label = { Text(lbl, maxLines = 1) })
            }
        }
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("BD Solar Shadow", "${result.city.name} | Shade=${fmt(result.currentShadowLengthM, 1)}m | Annual Loss=${fmt(result.estimatedAnnualShadeLossPct, 1)}% | Dec21=${fmt(result.shadedHoursWinterSolstice, 1)}h"))
            },
            modifier = Modifier.weight(1f).testTag("bd_copy_btn")
        ) {
            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy", maxLines = 1)
        }
        FilledTonalButton(onClick = { showSave = true }, modifier = Modifier.weight(1f).testTag("bd_save_preset_btn")) {
            Icon(Icons.Default.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Save Site", maxLines = 1)
        }
    }

    val avgCityPsh = result.city.monthlyPsh.average()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { onHandoffToLab("mppt_lab", mapOf("tab" to "IV_PV_CURVE")) },
            modifier = Modifier.weight(1f).testTag("bd_handoff_mppt")
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("MPPT Shade", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = {
                onHandoffToLab(
                    "solar_roi_lab",
                    mapOf(
                        "city" to result.city.name,
                        "psh" to String.format(java.util.Locale.US, "%.2f", avgCityPsh),
                        "shadeLossPct" to String.format(java.util.Locale.US, "%.1f", result.estimatedAnnualShadeLossPct)
                    )
                )
            },
            modifier = Modifier.weight(1f).testTag("bd_handoff_roi")
        ) {
            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Solar ROI", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
            onClick = {
                onHandoffToLab(
                    "solar_boq_lab",
                    mapOf(
                        "city" to result.city.name,
                        "psh" to String.format(java.util.Locale.US, "%.2f", avgCityPsh),
                        "shadeLossPct" to String.format(java.util.Locale.US, "%.1f", result.estimatedAnnualShadeLossPct)
                    )
                )
            },
            modifier = Modifier.weight(1f).testTag("bd_handoff_boq")
        ) {
            Text("BOQ PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    if (showSave) {
        SaveLabPresetDialog(
            title = "Save Bangladesh Site Preset", name = saveName, onNameChange = { saveName = it }, onDismiss = { showSave = false },
            onConfirm = {
                val lbl = saveName.trim().ifBlank { "${result.city.name} Site" }
                onSavePreset(BD_SOLAR_LAB_KEY, lbl, "H=${obsHeight}m · Loss ${fmt(result.estimatedAnnualShadeLossPct, 1)}%", "BD_SOL|${result.city.id}|$obsHeight|$obsDist|$obsBearing|$obsWidth")
                saveName = ""; showSave = false
            }
        )
    }
}

@Composable
private fun SunPathRowSubPane(
    city: BangladeshSolarEngine.BdCity,
    shadowResult: BangladeshSolarEngine.ShadowAnalysisResult,
    obsHeight: Double, obsDist: Double, obsBearing: Double, obsWidth: Double,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val lab = LocalLabColors.current
    var slopeLen by rememberSaveable { mutableStateOf("2.28") }
    var tilt by rememberSaveable { mutableStateOf("20") }
    var designHr by rememberSaveable { mutableStateOf("9.0") }

    val rowRes = remember(city, slopeLen, tilt, designHr) {
        BangladeshSolarEngine.computeRowSpacing(
            city = city,
            moduleSlopeLengthM = slopeLen.toDoubleOrNull() ?: 2.28,
            tiltDeg = tilt.toDoubleOrNull() ?: 20.0,
            designHourBst = designHr.toDoubleOrNull() ?: 9.0
        )
    }

    LaunchedEffect(rowRes) {
        if (rowRes.isValid) {
            onReportSnapshot(
                listOf(
                    "Min Row Pitch" to "${fmt(rowRes.minRowPitchM, 2)} m",
                    "Aisle Gap" to "${fmt(rowRes.aisleGapM, 2)} m",
                    "GCR" to fmt(rowRes.groundCoverageRatio, 2),
                    "Optimal Tilt (${city.name})" to "${fmt(rowRes.optimalAnnualTiltDeg, 1)}°"
                ),
                "Dec 21 zero-shade pitch: P = L·cos(β) + L·sin(β)·cos(γ−180°)/tan(α)"
            )
        }
    }

    SunPathShadowCanvas(shadowResult, obsHeight, obsDist, obsBearing, obsWidth)

    if (rowRes.isValid) {
        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth().testTag("bd_row_spacing_card")) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Inter-Row Zero-Shade Spacing (Dec 21, ${BangladeshSolarEngine.formatHourBst(designHr.toDoubleOrNull() ?: 9.0)} BST)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BdMetric("Min Row Pitch", "${fmt(rowRes.minRowPitchM, 2)} m", "Aisle ${fmt(rowRes.aisleGapM, 2)} m", Modifier.weight(1f), accent = lab.logicHigh)
                    BdMetric("GCR Ratio", fmt(rowRes.groundCoverageRatio, 2), "Opt Tilt ${fmt(rowRes.optimalAnnualTiltDeg, 1)}°", Modifier.weight(1f))
                }
                Text(
                    "Sun El ${fmt(rowRes.designElevationDeg, 1)}° · Az ${fmt(rowRes.designAzimuthDeg, 0)}° · Collector H ${fmt(rowRes.collectorHeightM, 2)} m",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    BdCard("PV Row Geometry") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = slopeLen, onValueChange = { slopeLen = it }, label = { Text("Slope L (m)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
            OutlinedTextField(value = tilt, onValueChange = { tilt = it }, label = { Text("Tilt β (°)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("08:30" to "8.5", "09:00" to "9.0", "09:30" to "9.5", "10:00" to "10.0").forEach { (lbl, h) ->
                FilterChip(selected = designHr == h, onClick = { designHr = h }, label = { Text(lbl) })
            }
        }
    }
}

@Composable
private fun SolarCalendarSubPane(
    city: BangladeshSolarEngine.BdCity,
    rows: List<BangladeshSolarEngine.MonthCalendarRow>,
    selectedMonth: Int,
    onSelectMonth: (Int) -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit,
    onHandoffToLab: (String, Map<String, String>) -> Unit
) {
    val avgPsh = rows.map { it.pshKwhM2Day }.average()
    val totalKwhKwp = rows.sumOf { it.estKwhPerKwpMonth }

    LaunchedEffect(city) {
        onReportSnapshot(
            listOf(
                "City" to "${city.name} (${city.division})",
                "Avg Annual PSH" to "${fmt(avgPsh, 2)} kWh/m²/d",
                "Est Annual Yield" to "${fmt(totalKwhKwp, 0)} kWh/kWp/yr",
                "Annual Rainfall" to "${fmt(rows.sumOf { it.rainMm }, 0)} mm"
            ),
            "Monthly kWh/kWp = PSH × days × PR (80% typical Bangladesh rooftop)"
        )
    }

    MonthlySolarCalendarChart(rows, selectedMonth)

    Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BdMetric("Avg PSH", "${fmt(avgPsh, 2)} h/d", "NASA/SREDA Base", Modifier.weight(1f))
            BdMetric("Annual Yield", "${fmt(totalKwhKwp, 0)} kWh", "per kWp (PR 80%)", Modifier.weight(1f))
        }
    }

    rows.forEach { row ->
        val selected = row.monthIndex == selectedMonth
        Surface(
            onClick = { onSelectMonth(row.monthIndex) },
            shape = RoundedCornerShape(12.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth().testTag("bd_cal_row_${row.monthIndex}")
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${row.monthName} · ${row.banglaSeason}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text("${fmt(row.pshKwhM2Day, 1)} PSH", fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                }
                Text(
                    "☀ ${BangladeshSolarEngine.formatHourBst(row.sunriseBst)}–${BangladeshSolarEngine.formatHourBst(row.sunsetBst)} (${fmt(row.dayLengthHr, 1)}h) · Tilt ${fmt(row.optimalTiltDeg, 0)}° · ${fmt(row.estKwhPerKwpMonth, 0)} kWh/kWp",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily
                )
                Text(
                    "Max ${fmt(row.maxTempC, 1)}°C · Rain ${fmt(row.rainMm, 0)} mm · RH ${fmt(row.humidityPct, 0)}% — ${row.advisory}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    OutlinedButton(
        onClick = { onHandoffToLab("mppt_lab", mapOf("tab" to "CLIPPING_LOSS")) },
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Model DC/AC Yield in MPPT Lab", maxLines = 1)
    }
}

@Composable
private fun LiveWeatherSubPane(
    city: BangladeshSolarEngine.BdCity,
    calendarRows: List<BangladeshSolarEngine.MonthCalendarRow>,
    selectedMonth: Int,
    weatherState: FetchState,
    onFetch: () -> Unit,
    onReportSnapshot: (List<Pair<String, String>>, String) -> Unit
) {
    val lab = LocalLabColors.current
    val cs = MaterialTheme.colorScheme

    Button(
        onClick = onFetch,
        enabled = weatherState !is FetchState.Loading,
        modifier = Modifier.fillMaxWidth().testTag("bd_fetch_weather_btn")
    ) {
        if (weatherState is FetchState.Loading) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = cs.onPrimary)
        } else {
            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (weatherState is FetchState.Loading) "Fetching ${city.name}…" else "Fetch Live Weather (${city.name})",
            maxLines = 1
        )
    }

    when (weatherState) {
        is FetchState.Idle -> {
            val base = calendarRows.getOrNull(selectedMonth - 1) ?: calendarRows.first()
            BdCard("Climatology Baseline (${city.name} — ${base.monthName})") {
                Text("Tap above to fetch real-time hourly GHI/DNI/DHI and 7-day solar forecast from Open-Meteo (no API key needed).", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BdMetric("Typical PSH", "${fmt(base.pshKwhM2Day, 1)} h/d", "Rain ${fmt(base.rainMm, 0)} mm/mo", Modifier.weight(1f))
                    BdMetric("Daytime High", "${fmt(base.maxTempC, 1)}°C", "RH ${fmt(base.humidityPct, 0)}%", Modifier.weight(1f))
                }
            }
        }
        is FetchState.Loading -> {}
        is FetchState.Error -> {
            Surface(shape = RoundedCornerShape(12.dp), color = lab.warningColor.copy(alpha = 0.12f), border = BorderStroke(1.dp, lab.warningColor.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Warning, contentDescription = "Weather error", tint = lab.warningColor)
                    Text("Live weather unavailable: ${weatherState.message}. Showing offline Bangladesh climatology in Solar Calendar.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        is FetchState.Loaded -> {
            val w = weatherState.data
            LaunchedEffect(w) {
                onReportSnapshot(
                    listOf(
                        "Live Weather" to "${w.cityName}: ${w.weatherLabel}",
                        "Temp / RH" to "${fmt(w.currentTempC, 1)}°C · ${w.currentHumidityPct}%",
                        "Live GHI / Cloud" to "${fmt(w.currentGhiWm2, 0)} W/m² · ${w.currentCloudPct}%",
                        "Today PSH" to "${fmt(w.dailyForecast.firstOrNull()?.pshKwhM2Day ?: 0.0, 2)} kWh/m²"
                    ),
                    "Live Open-Meteo Asia/Dhaka forecast (shortwave sum MJ/m² ÷ 3.6 = PSH)"
                )
            }
            Surface(shape = RoundedCornerShape(14.dp), color = lab.logicHigh.copy(alpha = 0.10f), border = BorderStroke(1.dp, lab.logicHigh.copy(alpha = 0.45f)), modifier = Modifier.fillMaxWidth().testTag("bd_live_weather_card")) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("LIVE · ${w.cityName} — ${w.weatherLabel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = lab.logicHigh)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BdMetric("Live GHI", "${fmt(w.currentGhiWm2, 0)} W/m²", "Cloud ${w.currentCloudPct}%", Modifier.weight(1f))
                        BdMetric("Temp / Wind", "${fmt(w.currentTempC, 1)}°C", "RH ${w.currentHumidityPct}% · ${fmt(w.currentWindKmh, 0)} km/h", Modifier.weight(1f))
                    }
                }
            }
            if (w.todayHourly.isNotEmpty()) {
                LiveIrradianceForecastChart(w.todayHourly)
            }
            BdCard("7-Day Solar & Weather Forecast") {
                w.dailyForecast.forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${d.dateIso.takeLast(5)} · ${d.weatherLabel}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                            Text("☀ ${d.sunrise}–${d.sunset} · Rain ${d.rainProbPct}% · UV ${fmt(d.uvMax, 0)}", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${fmt(d.pshKwhM2Day, 2)} PSH", style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = cs.primary)
                            Text("${fmt(d.tempMinC, 0)}–${fmt(d.tempMaxC, 0)}°C", style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = cs.onSurfaceVariant)
                        }
                    }
                    HorizontalDivider(color = cs.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

@Composable
private fun BdCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            content()
        }
    }
}

@Composable
private fun BdMetric(label: String, value: String, sub: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.onSurface) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)), modifier = modifier) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleSmall, fontFamily = JetBrainsMonoFontFamily, fontWeight = FontWeight.Bold, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(sub, style = MaterialTheme.typography.labelSmall, fontFamily = JetBrainsMonoFontFamily, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
