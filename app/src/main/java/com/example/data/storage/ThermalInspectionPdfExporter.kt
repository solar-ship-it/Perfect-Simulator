package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class ThermalSeverity(val label: String, val iecClass: String) {
    NORMAL("NORMAL", "Normal (<10°C ΔT)"),
    MINOR("MINOR", "CoA 1 (10–19.9°C ΔT)"),
    MAJOR("MAJOR", "CoA 2 (20–29.9°C ΔT)"),
    CRITICAL("CRITICAL", "CoA 3 (≥30°C ΔT)");

    companion object {
        fun classifyDeltaT(deltaTC: Double): ThermalSeverity = when {
            deltaTC >= 30.0 -> CRITICAL
            deltaTC >= 20.0 -> MAJOR
            deltaTC >= 10.0 -> MINOR
            else -> NORMAL
        }

        fun fromName(raw: String): ThermalSeverity =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MINOR
    }
}

data class ThermalDefectPreset(
    val label: String,
    val defaultAction: String
)

val THERMAL_DEFECT_PRESETS: List<ThermalDefectPreset> = listOf(
    ThermalDefectPreset(
        "Bypass Diode Short",
        "Test bypass diode continuity, replace junction box diode, and inspect busbars."
    ),
    ThermalDefectPreset(
        "Single Cell Hotspot",
        "Inspect module for micro-cracks, snail trails, or localized bird-dropping/leaf shading."
    ),
    ThermalDefectPreset(
        "Multi-Cell PID / Crack",
        "Perform EL imaging and IV-curve trace; schedule module replacement if Voc/Pmp degraded."
    ),
    ThermalDefectPreset(
        "DC Connector High Resistance",
        "De-energize string and recrimp/replace MC4 connector pair immediately to prevent arc fire."
    ),
    ThermalDefectPreset(
        "String Open-Circuit",
        "Check combiner fuse, MC4 terminations, and inverter MPPT input terminals."
    ),
    ThermalDefectPreset(
        "Junction Box Overheat",
        "Inspect terminal torque, check moisture ingress, and replace damaged junction box."
    ),
    ThermalDefectPreset(
        "Soiling / Shading",
        "Clean module surface or clear nearby shading obstruction; re-scan under clear irradiance."
    )
)

data class ThermalAnomalyRecord(
    val id: String,
    val stringId: String,
    val defectType: String,
    val maxTempC: Double,
    val deltaTC: Double,
    val severity: ThermalSeverity,
    val action: String,
    val photoUri: String = ""
)

data class ThermalInspectionMeta(
    val clientName: String = "Square Textiles Ltd. (Unit-2)",
    val siteAddress: String = "Plot 42-45, BSCIC Industrial Area, Tongi, Gazipur",
    val inspectorName: String = "Engr. M. Atikul Islam",
    val ambientTempC: Double = 33.5,
    val irradianceWm2: Double = 860.0,
    val emissivity: Double = 0.90,
    val droneModel: String = "DJI Matrice 30T (640×512 Radiometric)",
    val scanDate: String = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
)

object ThermalInspectionPdfExporter {

    private const val STORE_FILE = "thermal_inspections.json"

    fun defaultAnomalies(): List<ThermalAnomalyRecord> = listOf(
        ThermalAnomalyRecord(
            id = "th_1",
            stringId = "STRING-04",
            defectType = "Bypass Diode Short",
            maxTempC = 78.5,
            deltaTC = 32.0,
            severity = ThermalSeverity.classifyDeltaT(32.0),
            action = "Replace junction box diode and inspect bypass leads."
        ),
        ThermalAnomalyRecord(
            id = "th_2",
            stringId = "STRING-12",
            defectType = "Single Cell Hotspot",
            maxTempC = 68.0,
            deltaTC = 21.5,
            severity = ThermalSeverity.classifyDeltaT(21.5),
            action = "Check for micro-crack or localized shading leaf debris."
        ),
        ThermalAnomalyRecord(
            id = "th_3",
            stringId = "STRING-19",
            defectType = "DC Connector High Resistance",
            maxTempC = 82.0,
            deltaTC = 35.5,
            severity = ThermalSeverity.classifyDeltaT(35.5),
            action = "Recrimp MC4 connector pair immediately to prevent fire hazard."
        )
    )

    private fun storeFile(context: Context): File = File(context.filesDir, STORE_FILE)

    fun loadState(context: Context): Pair<ThermalInspectionMeta, List<ThermalAnomalyRecord>> {
        val f = storeFile(context)
        if (!f.exists()) return ThermalInspectionMeta() to defaultAnomalies()
        return runCatching {
            val root = JSONObject(f.readText(Charsets.UTF_8))
            val mObj = root.optJSONObject("meta")
            val meta = if (mObj != null) {
                ThermalInspectionMeta(
                    clientName = mObj.optString("clientName", ThermalInspectionMeta().clientName),
                    siteAddress = mObj.optString("siteAddress", ThermalInspectionMeta().siteAddress),
                    inspectorName = mObj.optString("inspectorName", ThermalInspectionMeta().inspectorName),
                    ambientTempC = mObj.optDouble("ambientTempC", 33.5),
                    irradianceWm2 = mObj.optDouble("irradianceWm2", 860.0),
                    emissivity = mObj.optDouble("emissivity", 0.90),
                    droneModel = mObj.optString("droneModel", ThermalInspectionMeta().droneModel),
                    scanDate = mObj.optString("scanDate", ThermalInspectionMeta().scanDate)
                )
            } else {
                ThermalInspectionMeta()
            }

            val arr = root.optJSONArray("anomalies") ?: JSONArray()
            val items = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val deltaT = o.optDouble("deltaTC", 0.0)
                    add(
                        ThermalAnomalyRecord(
                            id = o.optString("id", "th_${i + 1}"),
                            stringId = o.optString("stringId", "STRING-${i + 1}"),
                            defectType = o.optString("defectType", "Single Cell Hotspot"),
                            maxTempC = o.optDouble("maxTempC", meta.ambientTempC + deltaT),
                            deltaTC = deltaT,
                            severity = ThermalSeverity.fromName(
                                o.optString("severity", ThermalSeverity.classifyDeltaT(deltaT).name)
                            ),
                            action = o.optString("action", ""),
                            photoUri = o.optString("photoUri", "")
                        )
                    )
                }
            }
            meta to items
        }.getOrElse {
            ThermalInspectionMeta() to defaultAnomalies()
        }
    }

    fun saveState(
        context: Context,
        meta: ThermalInspectionMeta,
        anomalies: List<ThermalAnomalyRecord>
    ): Result<Unit> = runCatching {
        val mObj = JSONObject().apply {
            put("clientName", meta.clientName)
            put("siteAddress", meta.siteAddress)
            put("inspectorName", meta.inspectorName)
            put("ambientTempC", meta.ambientTempC)
            put("irradianceWm2", meta.irradianceWm2)
            put("emissivity", meta.emissivity)
            put("droneModel", meta.droneModel)
            put("scanDate", meta.scanDate)
        }
        val arr = JSONArray()
        anomalies.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("stringId", a.stringId)
                    put("defectType", a.defectType)
                    put("maxTempC", a.maxTempC)
                    put("deltaTC", a.deltaTC)
                    put("severity", a.severity.name)
                    put("action", a.action)
                    put("photoUri", a.photoUri)
                }
            )
        }
        val root = JSONObject().apply {
            put("meta", mObj)
            put("anomalies", arr)
        }
        val target = storeFile(context)
        val tmp = File(context.filesDir, "$STORE_FILE.tmp")
        tmp.writeText(root.toString(2), Charsets.UTF_8)
        if (!tmp.renameTo(target)) {
            target.writeText(root.toString(2), Charsets.UTF_8)
            tmp.delete()
        }
    }

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_')
            .ifBlank { "thermal_inspection_report.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun exportPdfToFile(
        context: Context,
        meta: ThermalInspectionMeta,
        anomalies: List<ThermalAnomalyRecord>,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val fileTag = meta.clientName.take(24).replace(Regex("[^A-Za-z0-9]"), "_").ifBlank { "site" }
        val file = safeFile(context, "thermal_inspection_${fileTag}.pdf")
        val doc = PdfDocument()

        val pageW = 595 // A4 Portrait width
        val pageH = 842 // A4 Portrait height
        val leftM = 34f
        val rightM = pageW - 34f
        val tableW = rightM - leftM

        val pTitle = Paint().apply { color = Color.rgb(153, 27, 27); textSize = 14.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pBrand = Paint().apply { color = Color.rgb(30, 58, 138); textSize = 11f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pSub = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 8.5f; isAntiAlias = true }
        val pBold = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 9.5f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val pText = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 8.5f; isAntiAlias = true }
        val pSmall = Paint().apply { color = Color.rgb(71, 85, 105); textSize = 7.5f; isAntiAlias = true }
        val pHeaderBg = Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL }
        val pStripeBg = Paint().apply { color = Color.rgb(248, 250, 252); style = Paint.Style.FILL }
        val pAccentBg = Paint().apply { color = Color.rgb(254, 242, 242); style = Paint.Style.FILL }
        val pBorder = Paint().apply { color = Color.rgb(203, 213, 225); strokeWidth = 0.8f; style = Paint.Style.STROKE }

        fun severityColor(sev: ThermalSeverity): Int = when (sev) {
            ThermalSeverity.CRITICAL -> Color.rgb(185, 28, 28)
            ThermalSeverity.MAJOR -> Color.rgb(194, 65, 12)
            ThermalSeverity.MINOR -> Color.rgb(161, 98, 7)
            ThermalSeverity.NORMAL -> Color.rgb(21, 128, 61)
        }

        fun clipText(text: String, maxChars: Int): String =
            if (text.length <= maxChars) text else text.take((maxChars - 1).coerceAtLeast(1)) + "…"

        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        fun drawFooter() {
            CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
            val fy = pageH - 22f
            canvas.drawLine(leftM, fy - 12f, rightM, fy - 12f, pBorder)
            val footerLeft = CompanyBrandingStore.resolveFooterText(
                branding = branding,
                defaultDocTitle = "IEC TS 62446-3 Thermography",
                fallbackAppLabel = "Thermal Drone Inspection"
            )
            canvas.drawText(clipText(footerLeft, 88), leftM, fy, pSmall)
            canvas.drawText("Page $pageNum", rightM - 34f, fy, pSmall)
        }

        var y = 30f

        // Branding Header Box
        canvas.drawRect(leftM, y, rightM, y + 72f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 72f, pBorder)

        val textStartX = if (logoBitmap != null) {
            runCatching {
                val scaled = Bitmap.createScaledBitmap(logoBitmap, 48, 48, true)
                canvas.drawBitmap(scaled, leftM + 10f, y + 12f, null)
            }
            leftM + 68f
        } else {
            leftM + 12f
        }

        val brandName = branding?.displayTitle("SOLAR PV ENGINEERING") ?: "SOLAR PV ENGINEERING"
        canvas.drawText(clipText(brandName, 48), textStartX, y + 18f, pBrand)
        canvas.drawText("DRONE THERMAL INSPECTION & THERMOGRAPHY REPORT", textStartX, y + 36f, pTitle)
        val subLine = branding?.tagline?.takeIf { it.isNotBlank() }
            ?: "IEC TS 62446-3 Aerial IR Hotspot Detection & Delta-T Severity Classification"
        canvas.drawText(clipText(subLine, 78), textStartX, y + 50f, pSub)
        val contact = branding?.contactLine().orEmpty()
        if (contact.isNotBlank()) {
            canvas.drawText(clipText(contact, 82), textStartX, y + 63f, pSmall)
        } else {
            canvas.drawText("Scan Date: ${meta.scanDate}   •   Inspector: ${meta.inspectorName}", textStartX, y + 63f, pSmall)
        }

        y += 84f

        // Metadata Grid
        canvas.drawRect(leftM, y, rightM, y + 18f, pHeaderBg)
        canvas.drawRect(leftM, y, rightM, y + 18f, pBorder)
        canvas.drawText("1. SITE & ENVIRONMENTAL SCAN CONDITIONS", leftM + 8f, y + 12.5f, pBold)
        y += 18f

        val metaRows = listOf(
            ("Client / Plant" to clipText(meta.clientName, 32)) to ("Scan Date" to meta.scanDate),
            ("Site Address" to clipText(meta.siteAddress, 32)) to ("Inspector" to clipText(meta.inspectorName, 26)),
            ("Ambient Temp" to "${fmt1(meta.ambientTempC)} °C") to ("Irradiance" to "${fmt0(meta.irradianceWm2)} W/m²"),
            ("Emissivity (ε)" to String.format(Locale.US, "%.2f", meta.emissivity)) to ("Camera / Drone" to clipText(meta.droneModel, 26))
        )
        val halfW = tableW / 2f
        metaRows.forEach { (leftPair, rightPair) ->
            canvas.drawRect(leftM, y, leftM + halfW, y + 18f, pBorder)
            canvas.drawRect(leftM + halfW, y, rightM, y + 18f, pBorder)
            canvas.drawText("${leftPair.first}:", leftM + 6f, y + 12.5f, pSmall)
            canvas.drawText(leftPair.second, leftM + 78f, y + 12.5f, pText)
            canvas.drawText("${rightPair.first}:", leftM + halfW + 6f, y + 12.5f, pSmall)
            canvas.drawText(rightPair.second, leftM + halfW + 76f, y + 12.5f, pText)
            y += 18f
        }

        y += 12f

        // KPI Summary Strip
        val critCount = anomalies.count { it.severity == ThermalSeverity.CRITICAL }
        val majorCount = anomalies.count { it.severity == ThermalSeverity.MAJOR }
        val minorCount = anomalies.count { it.severity == ThermalSeverity.MINOR }
        val maxTemp = anomalies.maxOfOrNull { it.maxTempC } ?: meta.ambientTempC
        val maxDelta = anomalies.maxOfOrNull { it.deltaTC } ?: 0.0

        val kpis = listOf(
            "Total" to "${anomalies.size}",
            "Critical" to "$critCount",
            "Major" to "$majorCount",
            "Minor" to "$minorCount",
            "Max Temp" to "${fmt1(maxTemp)}°C",
            "Max ΔT" to "+${fmt1(maxDelta)}°C"
        )
        val kpiW = tableW / kpis.size
        kpis.forEachIndexed { idx, (label, value) ->
            val x0 = leftM + idx * kpiW
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, if (idx == 1 && critCount > 0) pAccentBg else pHeaderBg)
            canvas.drawRect(x0, y, x0 + kpiW, y + 36f, pBorder)
            canvas.drawText(label, x0 + 6f, y + 13f, pSmall)
            canvas.drawText(value, x0 + 6f, y + 28f, pBold)
        }
        y += 48f

        // Table Header helper
        val colX = floatArrayOf(leftM, leftM + 64f, leftM + 178f, leftM + 224f, leftM + 266f, leftM + 324f, leftM + 360f, rightM)
        fun drawTableHeader() {
            canvas.drawRect(leftM, y, rightM, y + 20f, pHeaderBg)
            canvas.drawRect(leftM, y, rightM, y + 20f, pBorder)
            val headers = listOf("String ID", "Defect Type", "Max °C", "ΔT °C", "Severity", "Photo", "Corrective Action")
            headers.forEachIndexed { i, title ->
                canvas.drawText(title, colX[i] + 4f, y + 13.5f, pBold)
            }
            y += 20f
        }

        canvas.drawText("2. DETECTED THERMAL ANOMALIES & CORRECTIVE ACTION SCHEDULE", leftM, y - 4f, pBold)
        drawTableHeader()

        if (anomalies.isEmpty()) {
            canvas.drawRect(leftM, y, rightM, y + 26f, pBorder)
            canvas.drawText("No thermal anomalies recorded during this inspection scan.", leftM + 8f, y + 16f, pText)
            y += 26f
        } else {
            anomalies.forEachIndexed { idx, a ->
                val rowH = 28f
                if (y + rowH > pageH - 60f) {
                    drawFooter()
                    doc.finishPage(page)
                    pageNum += 1
                    page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
                    canvas = page.canvas
                    canvas.drawColor(Color.WHITE)
                    y = 36f
                    drawTableHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(leftM, y, rightM, y + rowH, pStripeBg)
                }
                canvas.drawRect(leftM, y, rightM, y + rowH, pBorder)
                for (c in 1 until colX.size - 1) {
                    canvas.drawLine(colX[c], y, colX[c], y + rowH, pBorder)
                }

                canvas.drawText(clipText(a.stringId, 11), colX[0] + 4f, y + 17f, pBold)
                canvas.drawText(clipText(a.defectType, 21), colX[1] + 4f, y + 17f, pText)
                canvas.drawText(fmt1(a.maxTempC), colX[2] + 4f, y + 17f, pText)
                canvas.drawText("+${fmt1(a.deltaTC)}", colX[3] + 4f, y + 17f, pBold)

                val pSev = Paint(pBold).apply { color = severityColor(a.severity); textSize = 8f }
                canvas.drawText(a.severity.label, colX[4] + 4f, y + 17f, pSev)

                canvas.drawText(if (a.photoUri.isNotBlank()) "Yes" else "—", colX[5] + 4f, y + 17f, pSmall)

                // Wrap corrective action across 2 compact lines
                val actionLine1 = clipText(a.action.take(36), 36)
                val actionLine2 = if (a.action.length > 36) clipText(a.action.drop(36).trim(), 36) else ""
                canvas.drawText(actionLine1, colX[6] + 4f, y + 12f, pSmall)
                if (actionLine2.isNotEmpty()) {
                    canvas.drawText(actionLine2, colX[6] + 4f, y + 22f, pSmall)
                }

                y += rowH
            }
        }

        // IEC TS 62446-3 Legend & Sign-Off
        y = max(y + 18f, y)
        if (y + 84f > pageH - 42f) {
            drawFooter()
            doc.finishPage(page)
            pageNum += 1
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            canvas.drawColor(Color.WHITE)
            y = 40f
        }
        canvas.drawText(
            "Delta-T Rules (IEC TS 62446-3): NORMAL <10°C  |  MINOR (CoA 1) 10–19.9°C  |  MAJOR (CoA 2) 20–29.9°C  |  CRITICAL (CoA 3) ≥30°C",
            leftM, y, pSmall
        )
        y += 42f
        canvas.drawLine(leftM, y, leftM + 170f, y, pBorder)
        canvas.drawLine(rightM - 170f, y, rightM, y, pBorder)
        canvas.drawText("Thermographer / Inspector Signature", leftM, y + 13f, pSmall)
        canvas.drawText("Plant / Client Representative", rightM - 170f, y + 13f, pSmall)

        drawFooter()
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
        context.startActivity(Intent.createChooser(intent, "Share Thermal Inspection PDF"))
    }

    private fun fmt1(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun fmt0(v: Double): String = String.format(Locale.US, "%.0f", v)
}
