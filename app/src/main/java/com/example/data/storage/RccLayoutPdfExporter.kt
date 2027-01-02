package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.domain.calculators.MonthlyShadePoint
import com.example.domain.calculators.ObstacleKind
import com.example.domain.calculators.PanelOrientation
import com.example.domain.calculators.PanelShadeState
import com.example.domain.calculators.RccLayoutInput
import com.example.domain.calculators.RccLayoutResult
import com.example.domain.calculators.RccMountingType
import com.example.domain.calculators.RoofObstacle
import com.example.domain.calculators.ShadeSeason
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.min

data class SavedRccLayout(
    val id: String,
    val name: String,
    val savedAtMs: Long,
    val systemCapacityKwp: Double,
    val moduleCount: Int,
    val input: RccLayoutInput
)

object RccLayoutPdfExporter {

    private const val STORE_FILE = "rcc_saved_layouts.json"

    private fun storeFile(context: Context): File = File(context.filesDir, STORE_FILE)

    fun loadLayouts(context: Context): List<SavedRccLayout> {
        val f = storeFile(context)
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(f.readText(Charsets.UTF_8))
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val inObj = o.optJSONObject("input") ?: continue
                    val obsArr = inObj.optJSONArray("obstacles") ?: JSONArray()
                    val obsList = buildList {
                        for (j in 0 until obsArr.length()) {
                            val ob = obsArr.optJSONObject(j) ?: continue
                            val kind = ObstacleKind.entries.firstOrNull {
                                it.name == ob.optString("kind")
                            } ?: ObstacleKind.WATER_TANK
                            add(
                                RoofObstacle(
                                    id = ob.optString("id", "obs_${j + 1}"),
                                    name = ob.optString("name", kind.label),
                                    kind = kind,
                                    xM = ob.optDouble("xM", 1.0),
                                    yM = ob.optDouble("yM", 1.0),
                                    widthM = ob.optDouble("widthM", kind.defaultW),
                                    depthM = ob.optDouble("depthM", kind.defaultD),
                                    heightM = ob.optDouble("heightM", kind.defaultH)
                                )
                            )
                        }
                    }
                    val input = RccLayoutInput(
                        roofLengthM = inObj.optDouble("roofLengthM", 24.0),
                        roofWidthM = inObj.optDouble("roofWidthM", 16.0),
                        parapetHeightM = inObj.optDouble("parapetHeightM", 1.05),
                        setbackM = inObj.optDouble("setbackM", 0.9),
                        walkwayWidthM = inObj.optDouble("walkwayWidthM", 1.0),
                        hasCentralWalkway = inObj.optBoolean("hasCentralWalkway", true),
                        latitudeDeg = inObj.optDouble("latitudeDeg", 23.81),
                        season = ShadeSeason.entries.firstOrNull { it.name == inObj.optString("season") } ?: ShadeSeason.WINTER_SOLSTICE,
                        sunHour = inObj.optDouble("sunHour", 10.0),
                        moduleWattWp = inObj.optDouble("moduleWattWp", 585.0),
                        moduleLengthM = inObj.optDouble("moduleLengthM", 2.278),
                        moduleWidthM = inObj.optDouble("moduleWidthM", 1.134),
                        moduleWeightKg = inObj.optDouble("moduleWeightKg", 28.5),
                        orientation = PanelOrientation.entries.firstOrNull { it.name == inObj.optString("orientation") } ?: PanelOrientation.PORTRAIT,
                        tiltDeg = inObj.optDouble("tiltDeg", 15.0),
                        mountingType = RccMountingType.entries.firstOrNull { it.name == inObj.optString("mountingType") } ?: RccMountingType.BALLAST,
                        autoShadeFreePitch = inObj.optBoolean("autoShadeFreePitch", true),
                        manualPitchM = inObj.optDouble("manualPitchM", 2.6),
                        windSpeedMs = inObj.optDouble("windSpeedMs", 45.0),
                        slabAllowableKnPerM2 = inObj.optDouble("slabAllowableKnPerM2", 1.20),
                        autoExcludeHeavyShade = inObj.optBoolean("autoExcludeHeavyShade", false),
                        obstacles = obsList
                    )
                    add(
                        SavedRccLayout(
                            id = o.optString("id", "lay_${i + 1}"),
                            name = o.optString("name", "RCC Layout ${i + 1}"),
                            savedAtMs = o.optLong("savedAtMs", System.currentTimeMillis()),
                            systemCapacityKwp = o.optDouble("systemCapacityKwp", 0.0),
                            moduleCount = o.optInt("moduleCount", 0),
                            input = input
                        )
                    )
                }
            }.sortedByDescending { it.savedAtMs }
        }.getOrDefault(emptyList())
    }

    fun saveLayout(
        context: Context,
        name: String,
        input: RccLayoutInput,
        result: RccLayoutResult
    ): Result<SavedRccLayout> = runCatching {
        val current = loadLayouts(context).toMutableList()
        val entry = SavedRccLayout(
            id = "lay_${UUID.randomUUID().toString().take(8)}",
            name = name.trim().ifBlank { "RCC ${fmt1(input.roofLengthM)}x${fmt1(input.roofWidthM)}m" },
            savedAtMs = System.currentTimeMillis(),
            systemCapacityKwp = result.systemCapacityKwp,
            moduleCount = result.totalModules,
            input = input
        )
        current.add(0, entry)
        writeAll(context, current.take(25))
        entry
    }

    fun deleteLayout(context: Context, id: String): List<SavedRccLayout> {
        val next = loadLayouts(context).filterNot { it.id == id }
        runCatching { writeAll(context, next) }
        return next
    }

    private fun writeAll(context: Context, list: List<SavedRccLayout>) {
        val arr = JSONArray()
        list.forEach { s ->
            val inp = s.input
            val obsArr = JSONArray()
            inp.obstacles.forEach { ob ->
                obsArr.put(
                    JSONObject().apply {
                        put("id", ob.id)
                        put("name", ob.name)
                        put("kind", ob.kind.name)
                        put("xM", ob.xM)
                        put("yM", ob.yM)
                        put("widthM", ob.widthM)
                        put("depthM", ob.depthM)
                        put("heightM", ob.heightM)
                    }
                )
            }
            val inObj = JSONObject().apply {
                put("roofLengthM", inp.roofLengthM)
                put("roofWidthM", inp.roofWidthM)
                put("parapetHeightM", inp.parapetHeightM)
                put("setbackM", inp.setbackM)
                put("walkwayWidthM", inp.walkwayWidthM)
                put("hasCentralWalkway", inp.hasCentralWalkway)
                put("latitudeDeg", inp.latitudeDeg)
                put("season", inp.season.name)
                put("sunHour", inp.sunHour)
                put("moduleWattWp", inp.moduleWattWp)
                put("moduleLengthM", inp.moduleLengthM)
                put("moduleWidthM", inp.moduleWidthM)
                put("moduleWeightKg", inp.moduleWeightKg)
                put("orientation", inp.orientation.name)
                put("tiltDeg", inp.tiltDeg)
                put("mountingType", inp.mountingType.name)
                put("autoShadeFreePitch", inp.autoShadeFreePitch)
                put("manualPitchM", inp.manualPitchM)
                put("windSpeedMs", inp.windSpeedMs)
                put("slabAllowableKnPerM2", inp.slabAllowableKnPerM2)
                put("autoExcludeHeavyShade", inp.autoExcludeHeavyShade)
                put("obstacles", obsArr)
            }
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("name", s.name)
                    put("savedAtMs", s.savedAtMs)
                    put("systemCapacityKwp", s.systemCapacityKwp)
                    put("moduleCount", s.moduleCount)
                    put("input", inObj)
                }
            )
        }
        val target = storeFile(context)
        val tmp = File(context.filesDir, "$STORE_FILE.tmp")
        tmp.writeText(arr.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(arr.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun safeFile(context: Context, name: String): File {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }.canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "rcc_solar_layout.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun exportPdfToFile(
        context: Context,
        layoutName: String,
        input: RccLayoutInput,
        result: RccLayoutResult,
        monthlyProfile: List<MonthlyShadePoint>,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val tag = layoutName.take(22).replace(Regex("[^A-Za-z0-9]"), "_").ifBlank { "roof" }
        val file = safeFile(context, "rcc_solar_layout_${tag}.pdf")
        val doc = PdfDocument()

        val pageW = 595 // A4 Portrait
        val pageH = 842
        val leftM = 32f
        val rightM = pageW - 32f
        val contentW = rightM - leftM

        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val pBrand = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 11f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pTitle = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pBold = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 9.2f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pText = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 8.4f; isAntiAlias = true }
        val pSmall = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 7.4f; isAntiAlias = true }
        val pHeaderBg = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }
        val pBorder = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 0.8f; style = Paint.Style.STROKE }

        var y = 26f
        // Branding Header
        canvas.drawRect(leftM, y, rightM, y + 66f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 66f, pBorder)
        val textX = if (logoBitmap != null) {
            runCatching {
                val scaled = Bitmap.createScaledBitmap(logoBitmap, 44, 44, true)
                canvas.drawBitmap(scaled, leftM + 10f, y + 11f, null)
            }
            leftM + 64f
        } else {
            leftM + 12f
        }
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        canvas.drawText(branding?.displayTitle("SOLAR PV ENGINEERING") ?: "SOLAR PV ENGINEERING", textX, y + 17f, pBrand)
        canvas.drawText("RCC ROOF SOLAR LAYOUT & SHADE REPORT", textX, y + 34f, pTitle)
        canvas.drawText("Project: ${layoutName.take(36)}  •  ${fmt1(input.roofLengthM)}×${fmt1(input.roofWidthM)} m  •  $dateStr", textX, y + 48f, pSmall)
        val contact = branding?.contactLine().orEmpty()
        if (contact.isNotBlank()) canvas.drawText(contact.take(78), textX, y + 59f, pSmall)

        y += 76f

        // Scaled 2D Blueprint Box
        val bpH = 228f
        canvas.drawRect(leftM, y, rightM, y + bpH, pBorder)
        canvas.drawText(
            "1. SCALED 2D RCC ROOF PLAN (${input.season.shortLabel} @ ${formatHourPdf(input.sunHour)}  •  Elev ${fmt1(result.solarAngles.elevationDeg)}°)",
            leftM + 8f, y + 14f, pBold
        )
        val pad = 20f
        val availW = contentW - pad * 2f
        val availH = bpH - 36f
        val scale = min(availW / input.roofLengthM.toFloat(), availH / input.roofWidthM.toFloat())
        val drawW = input.roofLengthM.toFloat() * scale
        val drawH = input.roofWidthM.toFloat() * scale
        val ox = leftM + (contentW - drawW) / 2f
        val oy = y + 22f + (availH - drawH) / 2f

        fun px(xm: Double): Float = ox + xm.toFloat() * scale
        fun py(ym: Double): Float = oy + ym.toFloat() * scale

        canvas.drawRect(ox, oy, ox + drawW, oy + drawH, Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL })
        canvas.drawRect(ox, oy, ox + drawW, oy + drawH, Paint().apply { color = Color.rgb(71, 85, 105); strokeWidth = 1.6f; style = Paint.Style.STROKE })

        val sb = input.setbackM.toFloat() * scale
        if (sb > 1f) {
            val pDash = Paint().apply {
                color = Color.rgb(37, 99, 235)
                strokeWidth = 0.8f
                style = Paint.Style.STROKE
                pathEffect = DashPathEffect(floatArrayOf(5f, 4f), 0f)
            }
            canvas.drawRect(ox + sb, oy + sb, ox + drawW - sb, oy + drawH - sb, pDash)
        }

        // Cast shadows
        val pParapetSh = Paint().apply { color = Color.argb(60, 15, 23, 42); style = Paint.Style.FILL }
        val pObsSh = Paint().apply { color = Color.argb(90, 15, 23, 42); style = Paint.Style.FILL }
        result.shadows.forEach { poly ->
            if (poly.points.size >= 3) {
                val path = Path().apply {
                    moveTo(px(poly.points.first().first), py(poly.points.first().second))
                    for (i in 1 until poly.points.size) lineTo(px(poly.points[i].first), py(poly.points[i].second))
                    close()
                }
                canvas.drawPath(path, if (poly.isParapet) pParapetSh else pObsSh)
            }
        }

        // Panels
        val pClear = Paint().apply { color = Color.rgb(29, 78, 216); style = Paint.Style.FILL }
        val pPart = Paint().apply { color = Color.rgb(217, 119, 6); style = Paint.Style.FILL }
        val pHeavy = Paint().apply { color = Color.rgb(220, 38, 38); style = Paint.Style.FILL }
        val pModStroke = Paint().apply { color = Color.WHITE; strokeWidth = 0.5f; style = Paint.Style.STROKE }
        result.placedModules.forEach { m ->
            val fill = when (m.shadeState) {
                PanelShadeState.CLEAR -> pClear
                PanelShadeState.PARTIAL -> pPart
                PanelShadeState.HEAVY -> pHeavy
            }
            val mx = px(m.xM)
            val my = py(m.yM)
            val mw = (m.widthM.toFloat() * scale).coerceAtLeast(1.5f)
            val mh = (m.depthM.toFloat() * scale).coerceAtLeast(1.5f)
            canvas.drawRect(mx, my, mx + mw, my + mh, fill)
            canvas.drawRect(mx, my, mx + mw, my + mh, pModStroke)
        }

        // Obstacles
        val pObsFill = Paint().apply { color = Color.rgb(71, 85, 105); style = Paint.Style.FILL }
        input.obstacles.forEach { ob ->
            val bx = px(ob.xM.coerceIn(0.0, input.roofLengthM))
            val by = py(ob.yM.coerceIn(0.0, input.roofWidthM))
            val bw = (ob.widthM.toFloat() * scale).coerceAtLeast(3f)
            val bd = (ob.depthM.toFloat() * scale).coerceAtLeast(3f)
            canvas.drawRect(bx, by, bx + bw, by + bd, pObsFill)
            canvas.drawText(ob.name.take(10), bx + 2f, by + bd / 2f + 3f, Paint().apply { color = Color.WHITE; textSize = 5.5f })
        }

        canvas.drawText(
            "Legend: Blue = Clear (${result.clearCount})   Amber = Partial (${result.partialShadeCount})   Red = Heavy (${result.heavyShadeCount})   Gray = Shadow / Obstacle",
            leftM + 8f, y + bpH - 7f, pSmall
        )
        y += bpH + 12f

        // KPI Summary Strip
        val kpis = listOf(
            "Capacity" to "${fmt2(result.systemCapacityKwp)} kWp",
            "Modules" to "${result.totalModules} pcs",
            "Annual Yield" to "${fmt1(result.annualYieldMwh)} MWh",
            "Pitch / Gap" to "${fmt2(result.usedPitchM)} / ${fmt2(result.clearRowGapM)}m",
            "Slab Load" to "${fmt2(result.uniformLoadKnPerM2)} kN/m²"
        )
        val kpiW = contentW / kpis.size
        kpis.forEachIndexed { i, (l, v) ->
            val x0 = leftM + i * kpiW
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, pHeaderBg)
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, pBorder)
            canvas.drawText(l, x0 + 6f, y + 13f, pSmall)
            canvas.drawText(v, x0 + 6f, y + 28f, pBold)
        }
        y += 46f

        // Annual 12-Month Shade Loss Bar Chart
        val chartH = 112f
        canvas.drawRect(leftM, y, rightM, y + chartH, pBorder)
        canvas.drawText("2. ANNUAL 12-MONTH AVERAGE SHADE LOSS PROFILE (%)", leftM + 8f, y + 14f, pBold)
        if (monthlyProfile.isNotEmpty()) {
            val maxLoss = (monthlyProfile.maxOfOrNull { it.avgShadeLossPct } ?: 10.0).coerceAtLeast(10.0)
            val plotX = leftM + 26f
            val plotW = contentW - 38f
            val plotBottom = y + chartH - 22f
            val plotMaxH = chartH - 44f
            val slotW = plotW / monthlyProfile.size
            val barW = slotW * 0.62f
            monthlyProfile.forEachIndexed { i, pt ->
                val bx = plotX + i * slotW + (slotW - barW) / 2f
                val bh = ((pt.avgShadeLossPct / maxLoss) * plotMaxH).toFloat().coerceAtLeast(2f)
                val barPaint = Paint().apply {
                    color = when {
                        pt.avgShadeLossPct >= 15.0 -> Color.rgb(220, 38, 38)
                        pt.avgShadeLossPct >= 7.0 -> Color.rgb(217, 119, 6)
                        else -> Color.rgb(22, 163, 74)
                    }
                    style = Paint.Style.FILL
                }
                canvas.drawRect(bx, plotBottom - bh, bx + barW, plotBottom, barPaint)
                canvas.drawText(fmt0(pt.avgShadeLossPct) + "%", bx, plotBottom - bh - 3f, Paint(pSmall).apply { textSize = 6.2f })
                canvas.drawText(pt.monthLabel, bx + 1f, plotBottom + 10f, Paint(pSmall).apply { textSize = 6.6f })
            }
        }
        y += chartH + 14f

        // Mounting & Preliminary BOM Table
        canvas.drawRect(leftM, y, rightM, y + 18f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 18f, pBorder)
        canvas.drawText("3. RCC STRUCTURAL CHECK & MOUNTING BOM ESTIMATE", leftM + 8f, y + 12.5f, pBold)
        y += 18f

        val rows = listOf(
            "Mounting System" to "${input.mountingType.label}  (Tilt ${fmt1(input.tiltDeg)}° • ${input.orientation.label})",
            "Structural Slab Verdict" to "${result.structuralNote}",
            "Wind Uplift (${fmt0(input.windSpeedMs)} m/s)" to "${fmt1(result.windUpliftKn)} kN  •  Total Dead Load ${fmt0(result.totalDeadLoadKg)} kg",
            "PV Modules (${fmt0(input.moduleWattWp)} Wp)" to "${result.bom.moduleCount} pcs  •  Suggested Inverter: ${fmt1(result.bom.suggestedInverterKw)} kW AC",
            "Aluminium Rails" to "${fmt1(result.bom.aluminiumRailMeters)} m  •  Mid/End Clamps: ${result.bom.midClamps} / ${result.bom.endClamps} pcs",
            "Ballast / Anchors" to if (input.mountingType == RccMountingType.BALLAST) "${result.bom.ballastBlocks} blocks (${fmt0(result.bom.ballastWeightKg)} kg)" else "${result.bom.anchorBolts} chemical anchor bolts",
            "Roof Obstacles" to "${input.obstacles.size} modeled  •  Parapet ${fmt2(input.parapetHeightM)} m  •  Setback ${fmt2(input.setbackM)} m"
        )
        rows.forEach { (k, v) ->
            canvas.drawRect(leftM, y, rightM, y + 20f, pBorder)
            canvas.drawText(k, leftM + 8f, y + 13.5f, pSmall)
            canvas.drawText(v.take(64), leftM + 170f, y + 13.5f, pText)
            y += 20f
        }

        // Engineer Signature & Client Acceptance Block
        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = canvas,
            x = leftM,
            y = y + 14f,
            width = contentW,
            engineerName = "",
            clientName = layoutName,
            dateStr = dateStr,
            branding = branding,
            accentColor = Color.rgb(30, 58, 138)
        )

        // Sign-off Footer & Page Watermark
        CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        val fy = pageH - 22f
        canvas.drawLine(leftM, fy - 12f, rightM, fy - 12f, pBorder)
        val footerText = CompanyBrandingStore.resolveFooterText(
            branding = branding,
            defaultDocTitle = "RCC Roof Solar Layout • $dateStr",
            fallbackAppLabel = "RCC Roof Solar Layout"
        )
        canvas.drawText(footerText.take(92), leftM, fy, pSmall)
        canvas.drawText("Page 1", rightM - 30f, fy, pSmall)

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun sharePdf(context: Context, file: File, subject: String): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share RCC Solar Layout PDF"))
    }

    private fun formatHourPdf(hour: Double): String {
        val h = hour.toInt().coerceIn(0, 23)
        val m = ((hour - h) * 60.0).toInt().coerceIn(0, 59)
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun fmt0(v: Double): String = String.format(Locale.US, "%.0f", v)
    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun fmt2(v: Double): String = String.format(Locale.US, "%.2f", v)
}
