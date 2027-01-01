package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SldProjectMeta(
    val projectName: String = "11kV/400V Substation & 500kWp Solar Net-Metering",
    val clientName: String = "Bengal Industrial Park Ltd.",
    val siteAddress: String = "Gazipur, Dhaka, Bangladesh",
    val utilityName: String = "DESCO / BPDB",
    val transformerKva: Double = 1000.0,
    val solarKwp: Double = 500.0,
    val primaryKv: Double = 11.0,
    val secondaryV: Double = 415.0,
    val acbRatingA: Int = 1600,
    val vcbRatingA: Int = 630,
    val pfiKvar: Int = 300,
    val drawingNo: String = "SLD-UTL-001",
    val revision: String = "R0",
    val engineerName: String = "MD Atikul Islam",
    val checkerName: String = "Lead Electrical PE"
)

object SingleLineDiagramPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "single_line_diagram.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun writeSldPdf(
        context: Context,
        meta: SldProjectMeta = SldProjectMeta(),
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "sld_utility_${meta.drawingNo}.pdf")
        val doc = PdfDocument()

        // Standard Landscape A4 Sheet: 842 x 595 points
        val pageW = 842
        val pageH = 595
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas

        val cBg = Color.WHITE
        val cBorder = Color.rgb(30, 41, 59)
        val cHt = Color.rgb(185, 28, 28)     // 11kV HT Red
        val cLt = Color.rgb(15, 118, 110)    // 400V LT Teal/Cyan
        val cSolar = Color.rgb(217, 119, 6)  // Solar Orange/Amber
        val cEarth = Color.rgb(22, 163, 74)  // Earth Green
        val cText = Color.rgb(15, 23, 42)
        val cMuted = Color.rgb(100, 116, 139)
        val cCardBg = Color.rgb(248, 250, 252)

        canvas.drawColor(cBg)

        // Outer & Inner Drawing Borders
        val outerM = 14f
        val innerM = 22f
        val pBorder = Paint().apply { color = cBorder; strokeWidth = 1.4f; style = Paint.Style.STROKE }
        val pInnerBorder = Paint().apply { color = cBorder; strokeWidth = 0.8f; style = Paint.Style.STROKE }
        canvas.drawRect(outerM, outerM, pageW - outerM, pageH - outerM, pBorder)
        canvas.drawRect(innerM, innerM, pageW - innerM, pageH - innerM, pInnerBorder)

        // Grid Coordinates along border (1..8 top, A..D left)
        val pGrid = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cMuted; textSize = 6.8f; typeface = Typeface.MONOSPACE }
        val colW = (pageW - innerM * 2) / 8f
        for (i in 1..8) {
            val cx = innerM + (i - 0.5f) * colW
            canvas.drawText("$i", cx - 2f, innerM - 3f, pGrid)
            canvas.drawText("$i", cx - 2f, pageH - innerM + 6.5f, pGrid)
        }
        val rowH = (pageH - innerM * 2) / 4f
        val letters = listOf("A", "B", "C", "D")
        for (j in 0..3) {
            val cy = innerM + (j + 0.5f) * rowH
            canvas.drawText(letters[j], innerM - 6.5f, cy + 2f, pGrid)
            canvas.drawText(letters[j], pageW - innerM + 2.5f, cy + 2f, pGrid)
        }

        // Shared Paints
        val pTextBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cText; textSize = 8.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pText = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cText; textSize = 7.5f }
        val pMono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cText; textSize = 7.4f; typeface = Typeface.MONOSPACE }
        val pMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cMuted; textSize = 6.8f }
        val pSymLine = Paint().apply { color = cText; strokeWidth = 1.2f; style = Paint.Style.STROKE }
        val pDash = Paint().apply {
            color = Color.rgb(148, 163, 184); strokeWidth = 0.9f; style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(4f, 3f), 0f)
        }

        // ─────────────────────────────────────────────────────────────────────
        // 1. TOP DRAWING BANNER (Company / SLD Header)
        // ─────────────────────────────────────────────────────────────────────
        val topBannerH = 46f
        canvas.drawRect(innerM, innerM, pageW - innerM, innerM + topBannerH, Paint().apply { color = Color.rgb(241, 245, 249) })
        canvas.drawLine(innerM, innerM + topBannerH, pageW - innerM, innerM + topBannerH, pInnerBorder)

        var bannerTextX = innerM + 12f
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val box = 36f
            val bgW = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(innerM + 8f, innerM + 5f, innerM + 8f + box, innerM + 5f + box), 4f, 4f, bgW)
            val sc = minOf((box - 6f) / logoBitmap.width, (box - 6f) / logoBitmap.height)
            val dw = logoBitmap.width * sc
            val dh = logoBitmap.height * sc
            val bx = innerM + 8f + (box - dw) / 2f
            val by = innerM + 5f + (box - dh) / 2f
            canvas.drawBitmap(logoBitmap, null, RectF(bx, by, bx + dw, by + dh), null)
            bannerTextX = innerM + 8f + box + 10f
        }

        val compTitle = branding?.displayTitle("PERFECT SIMULATOR ENGINEERING").orEmpty()
        canvas.drawText(compTitle.take(36), bannerTextX, innerM + 16f, pTextBold.apply { textSize = 11.5f })
        pTextBold.textSize = 8.5f
        val tagLine = branding?.tagline?.takeIf { it.isNotBlank() } ?: "Electrical Power Systems & Rooftop Solar EPC Division"
        canvas.drawText(tagLine.take(65), bannerTextX, innerM + 28f, pMuted)
        val contactStr = listOf(branding?.contactLine(), branding?.address).filter { !it.isNullOrBlank() }.joinToString("  •  ")
        if (contactStr.isNotBlank()) canvas.drawText(contactStr.take(85), bannerTextX, innerM + 39f, pMuted)

        val sldHeaderTitle = "SINGLE LINE DIAGRAM (SLD) — UTILITY NET-METERING"
        canvas.drawText(sldHeaderTitle, pageW - innerM - 12f - pTextBold.measureText(sldHeaderTitle), innerM + 18f, pTextBold)
        val sldSub = "Compliant with BDS IEC 61439, IEC 60909 & Bangladesh SREDA Net-Metering Guidelines"
        canvas.drawText(sldSub, pageW - innerM - 12f - pMuted.measureText(sldSub), innerM + 32f, pMuted)

        // ─────────────────────────────────────────────────────────────────────
        // 2. SCHEMATIC BUS HIERARCHY & EQUIPMENT DIAGRAM
        // ─────────────────────────────────────────────────────────────────────
        // Left Column (HT Incomer): X ~ 40 to 180
        val xHt = 100f
        var yHt = innerM + topBannerH + 20f

        // Grid Overhead Line Incomer
        canvas.drawText("11kV 3φ 50Hz UTILITY GRID", xHt - 40f, yHt, pTextBold.apply { color = cHt })
        pTextBold.color = cText
        canvas.drawText("Source: ${meta.utilityName} Substation", xHt - 40f, yHt + 11f, pMuted)
        canvas.drawLine(xHt, yHt + 16f, xHt, yHt + 40f, Paint().apply { color = cHt; strokeWidth = 2.2f })

        // Gang-Operated Disconnector (GOD) & Drop-Out Fuse (DOF)
        yHt += 40f
        canvas.drawRect(xHt - 14f, yHt, xHt + 14f, yHt + 18f, Paint().apply { color = cCardBg })
        canvas.drawRect(xHt - 14f, yHt, xHt + 14f, yHt + 18f, pInnerBorder)
        canvas.drawText("GOD / DOF", xHt - 12f, yHt + 12f, pMono)
        canvas.drawText("11kV 200A", xHt + 18f, yHt + 12f, pMuted)

        // Lightning Arrester tee-off
        canvas.drawLine(xHt, yHt + 9f, xHt - 44f, yHt + 9f, pSymLine)
        canvas.drawLine(xHt - 44f, yHt + 9f, xHt - 44f, yHt + 24f, pSymLine)
        canvas.drawRect(xHt - 52f, yHt + 24f, xHt - 36f, yHt + 38f, pInnerBorder)
        canvas.drawText("LA", xHt - 48f, yHt + 34f, pMono)
        canvas.drawLine(xHt - 44f, yHt + 38f, xHt - 44f, yHt + 46f, Paint().apply { color = cEarth; strokeWidth = 1.2f })
        canvas.drawText("⏚ < 5Ω", xHt - 54f, yHt + 54f, pMuted)

        // 11kV Vacuum Circuit Breaker (VCB)
        yHt += 28f
        canvas.drawLine(xHt, yHt - 10f, xHt, yHt, Paint().apply { color = cHt; strokeWidth = 2.2f })
        canvas.drawRect(xHt - 16f, yHt, xHt + 16f, yHt + 24f, Paint().apply { color = Color.rgb(254, 226, 226) })
        canvas.drawRect(xHt - 16f, yHt, xHt + 16f, yHt + 24f, Paint().apply { color = cHt; strokeWidth = 1.2f; style = Paint.Style.STROKE })
        canvas.drawText("11kV VCB", xHt - 14f, yHt + 15f, pTextBold.apply { color = cHt; textSize = 7.2f })
        pTextBold.color = cText
        pTextBold.textSize = 8.5f
        canvas.drawText("${meta.vcbRatingA}A 25kA", xHt + 20f, yHt + 11f, pMono)
        canvas.drawText("50/51/51N Relay", xHt + 20f, yHt + 21f, pMuted)

        // 11kV Metering CT/PT & Demarcation Line
        yHt += 34f
        canvas.drawLine(xHt, yHt - 10f, xHt, yHt, Paint().apply { color = cHt; strokeWidth = 2.2f })
        canvas.drawCircle(xHt, yHt + 8f, 8f, Paint().apply { color = Color.rgb(254, 243, 199); style = Paint.Style.FILL })
        canvas.drawCircle(xHt, yHt + 8f, 8f, pInnerBorder)
        canvas.drawText("CT/PT", xHt - 10f, yHt + 11f, pMono)
        canvas.drawText("0.2S Class CT 50/5A", xHt + 16f, yHt + 6f, pMuted)
        canvas.drawText("PT 11kV / 110V", xHt + 16f, yHt + 15f, pMuted)

        // Demarcation Box
        canvas.drawRect(xHt - 60f, yHt - 18f, xHt + 104f, yHt + 28f, pDash)
        canvas.drawText("UTILITY DEMARCATION POINT (AMR Net Meter)", xHt - 56f, yHt + 25f, pMuted)

        // 11kV / 415V Distribution Transformer
        yHt += 38f
        canvas.drawLine(xHt, yHt - 10f, xHt, yHt, Paint().apply { color = cHt; strokeWidth = 2.2f })
        canvas.drawCircle(xHt, yHt + 14f, 14f, Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL })
        canvas.drawCircle(xHt, yHt + 14f, 14f, pInnerBorder)
        canvas.drawCircle(xHt, yHt + 32f, 14f, Paint().apply { color = Color.rgb(241, 245, 249); style = Paint.Style.FILL })
        canvas.drawCircle(xHt, yHt + 32f, 14f, pInnerBorder)
        canvas.drawText("Δ", xHt - 3f, yHt + 17f, pTextBold)
        canvas.drawText("Y", xHt - 3f, yHt + 35f, pTextBold)
        canvas.drawText("${meta.transformerKva.toInt()} kVA Dyn11", xHt + 22f, yHt + 17f, pTextBold)
        canvas.drawText("${meta.primaryKv.toInt()}kV / ${meta.secondaryV.toInt()}V • 5%Z ONAN", xHt + 22f, yHt + 28f, pMuted)
        canvas.drawText("Neutral ⏚ < 1.0 Ω", xHt + 22f, yHt + 38f, pMuted)

        // ─────────────────────────────────────────────────────────────────────
        // 3. MAIN LT 400V SWITCHBOARD BUS (Center to Right)
        // ─────────────────────────────────────────────────────────────────────
        val busY = yHt + 68f
        canvas.drawLine(xHt, yHt + 46f, xHt, busY - 24f, Paint().apply { color = cLt; strokeWidth = 2.2f })

        // Main LT Air Circuit Breaker (ACB)
        canvas.drawRect(xHt - 18f, busY - 24f, xHt + 18f, busY - 4f, Paint().apply { color = Color.rgb(204, 251, 241) })
        canvas.drawRect(xHt - 18f, busY - 24f, xHt + 18f, busY - 4f, Paint().apply { color = cLt; strokeWidth = 1.2f; style = Paint.Style.STROKE })
        canvas.drawText("MAIN ACB", xHt - 14f, busY - 11f, pTextBold.apply { color = cLt; textSize = 7.0f })
        pTextBold.color = cText
        pTextBold.textSize = 8.5f
        canvas.drawText("${meta.acbRatingA}A 4P 50kA", xHt + 22f, busY - 14f, pMono)
        canvas.drawText("Micrologic LSI/LSIG", xHt + 22f, busY - 4f, pMuted)

        canvas.drawLine(xHt, busY - 4f, xHt, busY, Paint().apply { color = cLt; strokeWidth = 2.4f })

        // The Main Horizontal 400V LT Copper Busbar
        val busLeft = 70f
        val busRight = 540f
        val pMainBus = Paint().apply { color = cLt; strokeWidth = 4.2f }
        canvas.drawLine(busLeft, busY, busRight, busY, pMainBus)
        canvas.drawText("MAIN LT BUSBAR: 400V / 230V, 3φ 4-WIRE, 50Hz, 50kA 1s (HDHC COPPER)", busLeft, busY - 7f, pTextBold.apply { color = cLt })
        pTextBold.color = cText

        // Drop Feeder Columns below LT Bus:
        // Feeder 1: Solar PV Rooftop Incomer (X = 180)
        // Feeder 2: 300 kVAR APFC Capacitor Bank (X = 270)
        // Feeder 3: Production Motor Feeder 1 (X = 350)
        // Feeder 4: HVAC & Utilities (X = 425)
        // Feeder 5: Lighting & Spare (X = 495)

        fun drawFeeder(x: Float, label: String, mcbRating: String, loadDesc: String, isSolar: Boolean = false) {
            val pWire = Paint().apply { color = if (isSolar) cSolar else cBorder; strokeWidth = 1.6f }
            canvas.drawLine(x, busY, x, busY + 18f, pWire)
            // Breaker symbol
            val cbColor = if (isSolar) Color.rgb(254, 243, 199) else cCardBg
            canvas.drawRect(x - 12f, busY + 18f, x + 12f, busY + 34f, Paint().apply { color = cbColor })
            canvas.drawRect(x - 12f, busY + 18f, x + 12f, busY + 34f, pInnerBorder)
            canvas.drawText("MCCB", x - 10f, busY + 28f, pMono.apply { textSize = 6.4f })
            pMono.textSize = 7.4f
            canvas.drawLine(x, busY + 34f, x, busY + 54f, pWire)

            // Feeder Load Block
            canvas.drawRect(x - 28f, busY + 54f, x + 28f, busY + 98f, Paint().apply { color = cbColor })
            canvas.drawRect(x - 28f, busY + 54f, x + 28f, busY + 98f, pInnerBorder)
            canvas.drawText(label.take(12), x - 24f, busY + 67f, pTextBold.apply { textSize = 7.2f })
            pTextBold.textSize = 8.5f
            canvas.drawText(mcbRating, x - 24f, busY + 78f, pMono.apply { textSize = 6.8f })
            pMono.textSize = 7.4f
            canvas.drawText(loadDesc.take(14), x - 24f, busY + 89f, pMuted)
        }

        // 1. Solar Rooftop Incomer Feeder
        drawFeeder(185f, "SOLAR INCOMER", "MCCB 800A 4P", "${meta.solarKwp.toInt()} kWp PV", isSolar = true)
        // Draw solar array details below solar feeder
        canvas.drawText("• Array: ${meta.solarKwp.toInt()}kWp TOPCon", 158f, busY + 110f, pMuted)
        canvas.drawText("• Inverter: 500kW 3φ GTI", 158f, busY + 119f, pMuted)
        canvas.drawText("• DC/AC Type II SPD", 158f, busY + 128f, pMuted)
        canvas.drawText("• Bi-directional Export", 158f, busY + 137f, pMuted)

        // 2. APFC Capacitor Bank
        drawFeeder(275f, "APFC PFI BANK", "MCCB 630A 3P", "${meta.pfiKvar} kVAR Detuned")
        canvas.drawText("• 7% Detuned Reactor", 250f, busY + 110f, pMuted)
        canvas.drawText("• Target PF ≥ 0.98", 250f, busY + 119f, pMuted)

        // 3. Factory Production Feeder 1
        drawFeeder(355f, "PLANT FEEDER 1", "MCCB 400A 4P", "Motors & Drives")
        canvas.drawText("• 200kW VFD Machinery", 330f, busY + 110f, pMuted)

        // 4. Plant Feeder 2 (HVAC & Chiller)
        drawFeeder(430f, "PLANT FEEDER 2", "MCCB 315A 4P", "Chiller & HVAC")
        canvas.drawText("• 160kW Central Plant", 405f, busY + 110f, pMuted)

        // 5. Lighting & Sub-DB
        drawFeeder(505f, "LIGHTING & DB", "MCCB 160A 4P", "Factory Lights")
        canvas.drawText("• LED Highbay & Office", 480f, busY + 110f, pMuted)

        // ─────────────────────────────────────────────────────────────────────
        // 4. RIGHT COLUMN: TECHNICAL COMPLIANCE & SYMBOLS LEGEND
        // ─────────────────────────────────────────────────────────────────────
        val rightX = 560f
        var rightY = innerM + topBannerH + 16f
        val rightW = pageW - innerM - rightX - 8f

        // Technical Notes Box
        canvas.drawRect(rightX, rightY, rightX + rightW, rightY + 172f, Paint().apply { color = cCardBg })
        canvas.drawRect(rightX, rightY, rightX + rightW, rightY + 172f, pInnerBorder)
        canvas.drawText("ENGINEERING & COMPLIANCE NOTES", rightX + 8f, rightY + 14f, pTextBold)
        canvas.drawLine(rightX, rightY + 18f, rightX + rightW, rightY + 18f, pInnerBorder)

        val notes = listOf(
            "1. Interconnection conforms to BDS IEC 61727 and IEC 62116.",
            "2. Bi-directional energy meter is 3φ 4-wire Class 0.2S with optical port.",
            "3. VCB equipped with numeric overcurrent (50/51) & earth-fault (51N).",
            "4. Anti-islanding protection trips solar inverters in < 2.0 seconds.",
            "5. Total Harmonic Distortion: THD_V ≤ 3.0%, THD_I ≤ 5.0% at PCC.",
            "6. Copper earthing mesh achieves combined substation R < 1.0 Ω.",
            "7. Maximum AC voltage drop from inverters to LT busbar is < 1.0%.",
            "8. Net-metering capacity is capped within 70% of transformer rating."
        )
        notes.forEachIndexed { idx, n ->
            canvas.drawText(n.take(52), rightX + 8f, rightY + 32f + idx * 16.5f, pMuted)
        }

        // ─────────────────────────────────────────────────────────────────────
        // 5. CAD TITLE BLOCK (Bottom Right Corner)
        // ─────────────────────────────────────────────────────────────────────
        val tbW = 278f
        val tbH = 112f
        val tbX = pageW - innerM - tbW
        val tbY = pageH - innerM - tbH

        canvas.drawRect(tbX, tbY, pageW - innerM, pageH - innerM, Paint().apply { color = Color.rgb(241, 245, 249) })
        canvas.drawRect(tbX, tbY, pageW - innerM, pageH - innerM, pInnerBorder)

        // Horizontal dividers
        canvas.drawLine(tbX, tbY + 28f, pageW - innerM, tbY + 28f, pInnerBorder)
        canvas.drawLine(tbX, tbY + 54f, pageW - innerM, tbY + 54f, pInnerBorder)
        canvas.drawLine(tbX, tbY + 84f, pageW - innerM, tbY + 84f, pInnerBorder)
        // Vertical divider
        canvas.drawLine(tbX + 138f, tbY + 54f, tbX + 138f, pageH - innerM, pInnerBorder)

        canvas.drawText("PROJECT: ${meta.projectName.take(38)}", tbX + 6f, tbY + 12f, pTextBold)
        canvas.drawText("CLIENT: ${meta.clientName.take(38)}", tbX + 6f, tbY + 22f, pMuted)

        canvas.drawText("LOCATION: ${meta.siteAddress.take(40)}", tbX + 6f, tbY + 38f, pMuted)
        canvas.drawText("SYSTEM: 11kV/0.415kV 3φ 4W  •  Solar ${meta.solarKwp.toInt()}kWp  •  TX ${meta.transformerKva.toInt()}kVA", tbX + 6f, tbY + 48f, pTextBold.apply { textSize = 7.0f })
        pTextBold.textSize = 8.5f

        val todayDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        canvas.drawText("DRAWING NO: ${meta.drawingNo}", tbX + 6f, tbY + 66f, pMono)
        canvas.drawText("REV: ${meta.revision}   SCALE: N.T.S.", tbX + 6f, tbY + 77f, pMuted)

        canvas.drawText("DATE: $todayDate", tbX + 144f, tbY + 66f, pMono)
        canvas.drawText("STATUS: FOR APPROVAL", tbX + 144f, tbY + 77f, pTextBold.apply { color = cLt; textSize = 7.0f })
        pTextBold.color = cText
        pTextBold.textSize = 8.5f

        canvas.drawText("ENGINEER: ${meta.engineerName.take(18)}", tbX + 6f, tbY + 95f, pMuted)
        canvas.drawText("CHECKED: ${meta.checkerName.take(18)}", tbX + 144f, tbY + 95f, pMuted)
        canvas.drawText("Perfect Simulator v${BuildConfig.VERSION_NAME}", tbX + 6f, tbY + 106f, pMuted)
        canvas.drawText("SHEET 1 OF 1", tbX + 144f, tbY + 106f, pMuted)

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareSldPdf(
        context: Context,
        meta: SldProjectMeta = SldProjectMeta(),
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): Result<File> = runCatching {
        val file = writeSldPdf(context, meta, branding, logoBitmap)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Single Line Diagram (${meta.drawingNo}) — ${meta.projectName}")
            putExtra(Intent.EXTRA_TEXT, "CAD Single Line Diagram (SLD) for utility submission: ${meta.clientName} | 11kV Substation & ${meta.solarKwp.toInt()} kWp Solar PV Net-Metering.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Single Line Diagram PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }
}
