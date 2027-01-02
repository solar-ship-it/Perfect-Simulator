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
import com.example.domain.calculators.SolarBoqSummary
import com.example.domain.model.AppCurrency
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SolarProposalMeta(
    val clientName: String,
    val siteLocation: String,
    val systemKw: Double,
    val currency: AppCurrency,
    val peakSunHours: Double,
    val shadeLossPct: Double,
    val discountPct: Double,
    val marginPct: Double,
    val vatPct: Double,
    val notes: String = "Includes standard OEM warranties. Verify exact SREDA-listed inverter & module serials prior to utility net-metering submission."
)

object SolarBoqPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "solar_proposal.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun writeProposalPdf(
        context: Context,
        meta: SolarProposalMeta,
        summary: SolarBoqSummary,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "solar_boq_proposal_${meta.siteLocation.take(18)}.pdf")
        val doc = PdfDocument()
        val pageW = 595
        val pageH = 842
        val margin = 36f
        val contentW = pageW - margin * 2f
        val footerTop = pageH - 42f
        val bodyBottom = footerTop - 16f

        val primary = Color.rgb(15, 118, 110) // Deep solar teal
        val accent = Color.rgb(245, 158, 11) // Warm amber accent
        val dark = Color.rgb(15, 23, 42)
        val muted = Color.rgb(71, 85, 105)
        val border = Color.rgb(203, 213, 225)
        val cardBg = Color.rgb(248, 250, 252)
        val zebraBg = Color.rgb(241, 245, 249)

        val bgPrimary = Paint().apply { color = primary }
        val bgAccent = Paint().apply { color = accent }
        val bgCard = Paint().apply { color = cardBg }
        val bgZebra = Paint().apply { color = zebraBg }
        val linePaint = Paint().apply { color = border; strokeWidth = 0.8f }

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val subHeaderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(204, 251, 241); textSize = 9.5f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary; textSize = 10.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 9.0f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 8.8f
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dark; textSize = 8.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val monoBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primary; textSize = 9.8f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted; textSize = 8.0f
        }

        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNum).create())
        var canvas = page.canvas

        fun drawFooter() {
            CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
            canvas.drawLine(margin, footerTop, pageW - margin, footerTop, linePaint)
            val footerLeft = CompanyBrandingStore.resolveFooterText(
                branding = branding,
                defaultDocTitle = "Turnkey Solar PV Proposal",
                fallbackAppLabel = "Perfect Simulator v${BuildConfig.VERSION_NAME}"
            )
            canvas.drawText(footerLeft.take(86), margin, footerTop + 14f, mutedPaint)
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
            val contTitle = branding?.companyName?.takeIf { it.isNotBlank() }?.let { "$it — " }.orEmpty()
            canvas.drawText("${contTitle}Solar PV BOQ & Proposal — ${meta.clientName.ifBlank { "Client" }}".take(76), margin, 23f, boldPaint.apply { color = Color.WHITE })
            boldPaint.color = dark
            return 58f
        }

        // Hero Banner (with optional Company Profile & Logo)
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
            val lx = margin + (box - dw) / 2f
            val ly = 16f + (box - dh) / 2f
            canvas.drawBitmap(logoBitmap, null, RectF(lx, ly, lx + dw, ly + dh), null)
            textX = margin + box + 12f
        }

        if (hasBrand && branding != null) {
            canvas.drawText(branding.displayTitle("SOLAR PV PROPOSAL & BOQ").take(38), textX, 32f, titlePaint)
            val tag = branding.tagline.ifBlank { "Turnkey Solar PV Proposal & Bill of Quantities" }
            canvas.drawText(tag.take(66), textX, 47f, subHeaderPaint)
            val contact = listOf(branding.contactLine(), branding.address).filter { it.isNotBlank() }.joinToString("  •  ")
            if (contact.isNotBlank()) {
                canvas.drawText(contact.take(86), textX, 61f, subHeaderPaint)
            }
            canvas.drawText(
                "Prepared for: ${meta.clientName.ifBlank { "Valued Client" }}   •   Site: ${meta.siteLocation.ifBlank { "Bangladesh" }}   •   Date: $today",
                margin, 80f, subHeaderPaint
            )
            canvas.drawText(
                "System Size: ${fmt1(meta.systemKw)} kWp   •   Currency: ${meta.currency.code}   •   PSH: ${fmt1(meta.peakSunHours)} h/d   •   Shade Loss: ${fmt1(meta.shadeLossPct)}%",
                margin, 94f, subHeaderPaint
            )
        } else {
            canvas.drawText("SOLAR PV PROPOSAL & BOQ", textX, 34f, titlePaint)
            canvas.drawText(
                "Prepared for: ${meta.clientName.ifBlank { "Valued Client" }}   •   Site: ${meta.siteLocation.ifBlank { "Bangladesh" }}   •   Date: $today",
                textX, 56f, subHeaderPaint
            )
            canvas.drawText(
                "System Size: ${fmt1(meta.systemKw)} kWp   •   Currency: ${meta.currency.code}   •   PSH: ${fmt1(meta.peakSunHours)} h/d   •   Shade Loss: ${fmt1(meta.shadeLossPct)}%",
                textX, 72f, subHeaderPaint
            )
        }

        var y = bannerH + 22f

        // KPI Strip (4 boxes)
        val kpis = listOf(
            "TOTAL PRICE" to meta.currency.formatAmount(summary.grandTotal),
            "UNIT COST" to "${meta.currency.unitSymbol}${fmt1(summary.costPerWp)}/Wp",
            "EST. YIELD" to "${fmtComma(summary.estAnnualYieldKwh)} kWh/yr",
            "PAYBACK" to "${fmt1(summary.estSimplePaybackYr)} yrs"
        )
        val gap = 8f
        val boxW = (contentW - gap * 3f) / 4f
        kpis.forEachIndexed { idx, (label, valStr) ->
            val bx = margin + idx * (boxW + gap)
            canvas.drawRect(bx, y, bx + boxW, y + 48f, bgCard)
            canvas.drawRect(bx, y, bx + boxW, y + 2.5f, bgAccent)
            canvas.drawText(label, bx + 8f, y + 16f, mutedPaint)
            canvas.drawText(valStr.take(18), bx + 8f, y + 36f, monoBoldPaint)
        }
        y += 66f

        // BOQ Table
        canvas.drawText("BILL OF QUANTITIES (ITEMIZED)", margin, y, sectionPaint)
        y += 10f

        val colItem = margin + 4f
        val colQty = margin + 278f
        val colUnit = margin + 324f
        val colRate = margin + 372f
        val colTotal = pageW - margin - 4f

        fun drawTableHeader() {
            canvas.drawRect(margin, y, pageW - margin, y + 20f, bgPrimary)
            val prevColor = boldPaint.color
            boldPaint.color = Color.WHITE
            canvas.drawText("Item / Specification", colItem, y + 13.5f, boldPaint)
            canvas.drawText("Qty", colQty, y + 13.5f, boldPaint)
            canvas.drawText("Unit", colUnit, y + 13.5f, boldPaint)
            canvas.drawText("Rate", colRate, y + 13.5f, boldPaint)
            val totLbl = "Amount"
            canvas.drawText(totLbl, colTotal - boldPaint.measureText(totLbl), y + 13.5f, boldPaint)
            boldPaint.color = prevColor
            y += 20f
        }

        drawTableHeader()
        summary.items.forEachIndexed { idx, item ->
            if (y + 30f > bodyBottom) {
                y = newPage()
                drawTableHeader()
            }
            if (idx % 2 == 1) canvas.drawRect(margin, y, pageW - margin, y + 28f, bgZebra)
            canvas.drawText(item.title.take(40), colItem, y + 11.5f, boldPaint)
            canvas.drawText(item.spec.take(48), colItem, y + 22.5f, mutedPaint)
            canvas.drawText(fmt1(item.quantity).removeSuffix(".0"), colQty, y + 16f, monoPaint)
            canvas.drawText(item.unit, colUnit, y + 16f, bodyPaint)
            canvas.drawText(meta.currency.formatAmount(item.unitPrice).take(14), colRate, y + 16f, monoPaint)
            val amt = meta.currency.formatAmount(item.lineTotal)
            canvas.drawText(amt, colTotal - monoPaint.measureText(amt), y + 16f, monoPaint)
            y += 28f
            canvas.drawLine(margin, y, pageW - margin, y, linePaint)
        }

        y += 14f
        if (y + 130f > bodyBottom) y = newPage()

        // Totals Block
        val totX = margin + contentW * 0.50f
        val totW = contentW * 0.50f
        canvas.drawRect(totX, y, totX + totW, y + 116f, bgCard)
        canvas.drawLine(totX, y, totX + totW, y, linePaint)
        var ty = y + 16f
        fun totRow(label: String, value: String, isGrand: Boolean = false) {
            val p = if (isGrand) sectionPaint else bodyPaint
            val vp = if (isGrand) monoBoldPaint else monoPaint
            canvas.drawText(label, totX + 10f, ty, p)
            canvas.drawText(value, totX + totW - 10f - vp.measureText(value), ty, vp)
            ty += if (isGrand) 20f else 15.5f
        }
        totRow("Equipment / BOS / Services", meta.currency.formatAmount(summary.baseSubtotal))
        if (summary.discountAmount > 0.0) totRow("Discount (${fmt1(meta.discountPct)}%)", "- ${meta.currency.formatAmount(summary.discountAmount)}")
        if (summary.marginAmount > 0.0) totRow("EPC Margin (${fmt1(meta.marginPct)}%)", meta.currency.formatAmount(summary.marginAmount))
        totRow("VAT / Tax (${fmt1(meta.vatPct)}%)", meta.currency.formatAmount(summary.vatAmount))
        canvas.drawLine(totX + 8f, ty - 9f, totX + totW - 8f, ty - 9f, linePaint)
        totRow("GRAND TOTAL", meta.currency.formatAmount(summary.grandTotal), isGrand = true)
        totRow("Est. Annual Savings", "${meta.currency.formatAmount(summary.estAnnualSavings)}/yr")

        y += 134f
        if (y + 125f > bodyBottom) y = newPage()

        // Terms & Signature
        canvas.drawText("NOTES & COMPLIANCE", margin, y, sectionPaint)
        y += 13f
        canvas.drawText(meta.notes.take(105), margin, y, mutedPaint)
        if (meta.notes.length > 105) {
            y += 11f
            canvas.drawText(meta.notes.drop(105).take(105), margin, y, mutedPaint)
        }
        y += 16f
        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = canvas,
            x = margin,
            y = y,
            width = contentW,
            engineerName = "",
            clientName = meta.clientName,
            dateStr = today,
            branding = branding,
            accentColor = primary
        )

        drawFooter()
        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareProposalPdf(
        context: Context,
        meta: SolarProposalMeta,
        summary: SolarBoqSummary,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): Result<File> = runCatching {
        val file = writeProposalPdf(context, meta, summary, branding, logoBitmap)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Solar PV Proposal (${fmt1(meta.systemKw)} kWp) — ${meta.clientName}")
            putExtra(Intent.EXTRA_TEXT, "Turnkey Solar BOQ total: ${meta.currency.formatAmount(summary.grandTotal)} | Est. Payback: ${fmt1(summary.estSimplePaybackYr)} yrs")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Solar Proposal PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }

    private fun fmt1(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun fmtComma(v: Double) = String.format(Locale.US, "%,.0f", v)
}
