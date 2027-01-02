package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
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

object SiteAuditPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "site_audit_report.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun writeAuditPdf(
        context: Context,
        record: SavedSiteAuditRecord,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "solar_site_audit_${record.clientName.take(18)}.pdf")
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 36f
        val contentW = pageW - margin * 2f
        val footerTop = pageH - 42f
        val bodyBottom = footerTop - 16f

        val primary = Color.rgb(15, 118, 110)
        val accent = Color.rgb(245, 158, 11)
        val dark = Color.rgb(15, 23, 42)
        val muted = Color.rgb(71, 85, 105)
        val border = Color.rgb(203, 213, 225)
        val cardBg = Color.rgb(248, 250, 252)
        val zebraBg = Color.rgb(241, 245, 249)
        val passCol = Color.rgb(22, 163, 74)
        val attnCol = Color.rgb(217, 119, 6)
        val failCol = Color.rgb(220, 38, 38)

        val bgPrimary = Paint().apply { color = primary }
        val bgAccent = Paint().apply { color = accent }
        val bgCard = Paint().apply { color = cardBg }
        val bgZebra = Paint().apply { color = zebraBg }
        val linePaint = Paint().apply { color = border; strokeWidth = 0.8f }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 17f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(204, 251, 241); textSize = 9.0f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary; textSize = 10.2f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 8.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 8.4f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 8.3f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 7.6f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted; textSize = 7.9f
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(record.createdAtMs.takeIf { it > 0 } ?: System.currentTimeMillis()))
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas

        fun drawFooter() {
            CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
            canvas.drawLine(margin, footerTop, pageW - margin, footerTop, linePaint)
            val left = CompanyBrandingStore.resolveFooterText(
                branding = branding,
                defaultDocTitle = "Site Audit & Commissioning Report",
                fallbackAppLabel = "Perfect Simulator v${BuildConfig.VERSION_NAME}"
            )
            canvas.drawText(left.take(86), margin, footerTop + 14f, mutedPaint)
            val pn = "Page $pageNum"
            canvas.drawText(pn, pageW - margin - mutedPaint.measureText(pn), footerTop + 14f, mutedPaint)
        }

        fun newPage(): Float {
            drawFooter()
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
            canvas = page.canvas
            canvas.drawRect(0f, 0f, pageW.toFloat(), 36f, bgPrimary)
            canvas.drawRect(0f, 36f, pageW.toFloat(), 39f, bgAccent)
            val hdr = branding?.companyName?.takeIf { it.isNotBlank() }?.let { "$it — " }.orEmpty()
            canvas.drawText("${hdr}Site Audit & Commissioning — ${record.clientName}".take(76), margin, 23f, boldPaint.apply { color = Color.WHITE })
            boldPaint.color = dark
            return 56f
        }

        // Hero Banner
        val hasBrand = branding != null && (branding.hasBrandText || logoBitmap != null)
        val bannerH = if (hasBrand) 104f else 84f
        canvas.drawRect(0f, 0f, pageW.toFloat(), bannerH, bgPrimary)
        canvas.drawRect(0f, bannerH, pageW.toFloat(), bannerH + 4f, bgAccent)

        var textX = margin
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val box = 58f
            val bgWhite = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawRoundRect(RectF(margin, 16f, margin + box, 16f + box), 6f, 6f, bgWhite)
            val scale = minOf((box - 8f) / logoBitmap.width, (box - 8f) / logoBitmap.height)
            val dw = logoBitmap.width * scale
            val dh = logoBitmap.height * scale
            canvas.drawBitmap(logoBitmap, null, RectF(margin + (box - dw) / 2f, 16f + (box - dh) / 2f, margin + (box + dw) / 2f, 16f + (box + dh) / 2f), null)
            textX = margin + box + 12f
        }

        if (hasBrand && branding != null) {
            canvas.drawText(branding.displayTitle("SITE AUDIT & COMMISSIONING KIT").take(38), textX, 32f, titlePaint)
            canvas.drawText(branding.tagline.ifBlank { "Solar PV Site Survey & Commissioning Test Certificate" }.take(66), textX, 47f, subHeaderPaint)
            val contact = listOf(branding.contactLine(), branding.address).filter { it.isNotBlank() }.joinToString("  •  ")
            if (contact.isNotBlank()) canvas.drawText(contact.take(86), textX, 61f, subHeaderPaint)
            canvas.drawText("Client: ${record.clientName}  •  Utility: ${record.utilityName}  •  Date: $today".take(88), margin, 80f, subHeaderPaint)
            canvas.drawText("Site: ${record.siteAddress.ifBlank { "Bangladesh" }}  •  Inspector: ${record.inspectorName.ifBlank { "Site Engineer" }}".take(88), margin, 94f, subHeaderPaint)
        } else {
            canvas.drawText("SOLAR SITE AUDIT & COMMISSIONING", textX, 34f, titlePaint)
            canvas.drawText("Client: ${record.clientName}  •  Utility: ${record.utilityName}  •  Date: $today".take(88), textX, 56f, subHeaderPaint)
            canvas.drawText("Site: ${record.siteAddress.ifBlank { "Bangladesh" }}  •  Inspector: ${record.inspectorName.ifBlank { "Site Engineer" }}".take(88), textX, 72f, subHeaderPaint)
        }

        var y = bannerH + 20f

        val score = LocalReportHistoryStore.evaluateAuditScore(record)
        val verdictColor = when (score.verdict) {
            AuditVerdict.PASS -> passCol
            AuditVerdict.CONDITIONAL -> attnCol
            AuditVerdict.FAIL -> failCol
        }

        // Readiness Score & Verdict Card
        canvas.drawText("1. AUDIT SCORE & COMMISSIONING VERDICT", margin, y, sectionPaint)
        y += 8f
        canvas.drawRect(margin, y, pageW - margin, y + 36f, bgCard)
        canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        val vBox = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = verdictColor }
        canvas.drawRoundRect(RectF(margin + 8f, y + 7f, margin + 128f, y + 29f), 4f, 4f, vBox)
        canvas.drawText(
            "${score.verdict.label} (${score.overallScorePct}%)",
            margin + 14f,
            y + 21f,
            badgePaint
        )
        canvas.drawText(
            "Checklist ${score.checklistScorePct}% (${score.passCount} Pass, ${score.attnCount} Attn, ${score.failCount} Fail, ${score.criticalFailCount} Crit)  •  Electrical ${score.electricalChecksPassed}/${score.electricalChecksTotal}",
            margin + 138f,
            y + 21f,
            monoPaint
        )
        y += 48f

        // Site Summary Card
        canvas.drawText("2. SITE SURVEY METADATA", margin, y, sectionPaint)
        y += 8f
        canvas.drawRect(margin, y, pageW - margin, y + 54f, bgCard)
        canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        val col2 = margin + contentW * 0.50f
        canvas.drawText("Roof Type: ${record.roofType}", margin + 10f, y + 16f, bodyPaint)
        canvas.drawText("Sanctioned Load: ${audPdfFmt(record.meterLoadKw)} kW", col2, y + 16f, monoPaint)
        canvas.drawText("Usable Roof Area: ${audPdfFmt(record.roofAreaSqm)} m²", margin + 10f, y + 32f, monoPaint)
        canvas.drawText("Tilt / Azimuth: ${audPdfFmt(record.tiltDeg)}° / ${audPdfFmt(record.azimuthDeg)}°", col2, y + 32f, monoPaint)
        canvas.drawText("Inverter S/N: ${record.inverterSn.ifBlank { "—" }}", margin + 10f, y + 46f, monoPaint)
        canvas.drawText("Net Meter S/N: ${record.netMeterSn.ifBlank { "—" }}", col2, y + 46f, monoPaint)
        y += 68f

        // Pre-Install Checklist
        val passCnt = score.passCount
        val failCnt = score.failCount
        val attnCnt = score.attnCount
        canvas.drawText("3. PRE-INSTALLATION & SAFETY CHECKLIST (Pass: $passCnt • Attn: $attnCnt • Fail: $failCnt • Score: ${score.checklistScorePct}%)", margin, y, sectionPaint)
        y += 8f
        canvas.drawRect(margin, y, pageW - margin, y + 18f, bgPrimary)
        boldPaint.color = Color.WHITE
        canvas.drawText("Section / Wt", margin + 6f, y + 12f, boldPaint)
        canvas.drawText("Inspection Item & Defect Note", margin + 96f, y + 12f, boldPaint)
        canvas.drawText("Status", pageW - margin - 52f, y + 12f, boldPaint)
        boldPaint.color = dark
        y += 18f

        record.checklist.forEachIndexed { idx, item ->
            if (y + 20f > bodyBottom) y = newPage()
            if (idx % 2 == 1) canvas.drawRect(margin, y, pageW - margin, y + 18f, bgZebra)
            val secLabel = if (item.critical) "${item.section.take(10)} [CRIT]" else "${item.section.take(11)} W${item.weight}"
            canvas.drawText(secLabel, margin + 6f, y + 12f, mutedPaint)
            val txt = if (item.note.isNotBlank()) "${item.title} (${item.note})" else item.title
            canvas.drawText(txt.take(66), margin + 96f, y + 12f, bodyPaint)
            val bColor = when (item.status) {
                AuditCheckStatus.PASS -> passCol
                AuditCheckStatus.ATTENTION -> attnCol
                AuditCheckStatus.FAIL -> failCol
                AuditCheckStatus.NA -> muted
            }
            val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bColor }
            val bx = pageW - margin - 54f
            canvas.drawRoundRect(RectF(bx, y + 3f, bx + 48f, y + 15f), 4f, 4f, pillPaint)
            val lbl = item.status.label.uppercase(Locale.US)
            canvas.drawText(lbl, bx + (48f - badgePaint.measureText(lbl)) / 2f, y + 11.5f, badgePaint)
            y += 18f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        }

        y += 16f
        if (y + 90f > bodyBottom) y = newPage()

        // PV String Commissioning Log
        canvas.drawText("4. PV STRING COMMISSIONING LOG (IEC 62446)", margin, y, sectionPaint)
        y += 8f
        canvas.drawRect(margin, y, pageW - margin, y + 18f, bgPrimary)
        boldPaint.color = Color.WHITE
        val sx0 = margin + 6f
        val sx1 = margin + 74f
        val sx2 = margin + 138f
        val sx3 = margin + 202f
        val sx4 = margin + 266f
        val sx5 = margin + 332f
        val sx6 = margin + 412f
        canvas.drawText("String", sx0, y + 12f, boldPaint)
        canvas.drawText("Voc (V)", sx1, y + 12f, boldPaint)
        canvas.drawText("Vmp (V)", sx2, y + 12f, boldPaint)
        canvas.drawText("Isc (A)", sx3, y + 12f, boldPaint)
        canvas.drawText("Imp (A)", sx4, y + 12f, boldPaint)
        canvas.drawText("IR (MΩ)", sx5, y + 12f, boldPaint)
        canvas.drawText("Polarity / Check", sx6, y + 12f, boldPaint)
        boldPaint.color = dark
        y += 18f

        val avgVoc = record.strings.map { it.vocV }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        record.strings.forEachIndexed { idx, row ->
            if (y + 19f > bodyBottom) y = newPage()
            if (idx % 2 == 1) canvas.drawRect(margin, y, pageW - margin, y + 18f, bgZebra)
            val vocSpreadPct = if (avgVoc > 1.0) kotlin.math.abs(row.vocV - avgVoc) / avgVoc * 100.0 else 0.0
            val ok = row.polarityOk && row.insulationMOhm >= 1.0 && vocSpreadPct <= 5.0
            canvas.drawText(row.label.take(10), sx0, y + 12f, boldPaint)
            canvas.drawText(audPdfFmt(row.vocV), sx1, y + 12f, monoPaint)
            canvas.drawText(audPdfFmt(row.vmpV), sx2, y + 12f, monoPaint)
            canvas.drawText(audPdfFmt(row.iscA), sx3, y + 12f, monoPaint)
            canvas.drawText(audPdfFmt(row.impA), sx4, y + 12f, monoPaint)
            canvas.drawText(audPdfFmt(row.insulationMOhm), sx5, y + 12f, monoPaint)
            val statusTxt = when {
                !row.polarityOk -> "FAIL: Polarity"
                row.insulationMOhm < 1.0 -> "FAIL: Low IR"
                vocSpreadPct > 5.0 -> "WARN: Δ${audPdfFmt(vocSpreadPct)}%"
                else -> "OK (Pass)"
            }
            val prevCol = monoPaint.color
            monoPaint.color = if (ok) passCol else if (!row.polarityOk || row.insulationMOhm < 1.0) failCol else attnCol
            canvas.drawText(statusTxt, sx6, y + 12f, monoPaint)
            monoPaint.color = prevCol
            y += 18f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        }

        y += 16f
        if (y + 92f > bodyBottom) y = newPage()

        // Earthing, AC & RCD Tests
        canvas.drawText("5. EARTHING, AC VOLTAGE & RCD VERIFICATION", margin, y, sectionPaint)
        y += 8f
        canvas.drawRect(margin, y, pageW - margin, y + 48f, bgCard)
        canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        val c2 = margin + contentW * 0.34f
        val c3 = margin + contentW * 0.67f
        canvas.drawText("Earth Pit R: ${audPdfFmt(record.earthPitOhm)} Ω", margin + 10f, y + 18f, monoPaint)
        canvas.drawText("AC Insul. IR: ${audPdfFmt(record.insulationMOhm)} MΩ", c2, y + 18f, monoPaint)
        canvas.drawText("RCD Trip: ${audPdfFmt(record.rcdTripMs)} ms", c3, y + 18f, monoPaint)
        canvas.drawText("L-N: ${audPdfFmt(record.acLN)} V", margin + 10f, y + 36f, monoPaint)
        canvas.drawText("L-E: ${audPdfFmt(record.acLE)} V", c2, y + 36f, monoPaint)
        canvas.drawText("N-E: ${audPdfFmt(record.acNE)} V", c3, y + 36f, monoPaint)
        y += 62f

        if (record.notes.isNotBlank()) {
            canvas.drawText("OBSERVATIONS & REMARKS", margin, y, sectionPaint)
            y += 13f
            canvas.drawText(record.notes.take(102), margin, y, mutedPaint)
            if (record.notes.length > 102) {
                y += 11f
                canvas.drawText(record.notes.drop(102).take(102), margin, y, mutedPaint)
            }
            y += 22f
        }

        if (y + 94f > bodyBottom) y = newPage()
        y += 8f
        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = canvas,
            x = margin,
            y = y,
            width = contentW,
            engineerName = record.inspectorName,
            clientName = record.clientName,
            branding = branding,
            accentColor = primary
        )

        drawFooter()
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareAuditPdf(
        context: Context,
        record: SavedSiteAuditRecord,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): Result<File> = runCatching {
        val file = writeAuditPdf(context, record, branding, logoBitmap)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Solar Site Audit & Commissioning — ${record.clientName}")
            putExtra(Intent.EXTRA_TEXT, "Site: ${record.siteAddress} | Earth: ${audPdfFmt(record.earthPitOhm)} Ω | Strings tested: ${record.strings.size}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Site Audit PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }

    private fun audPdfFmt(v: Double): String = String.format(Locale.US, "%.1f", v)
}
