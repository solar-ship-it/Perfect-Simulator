package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.domain.calculators.BessDispatchInput
import com.example.domain.calculators.BessDispatchResult
import com.example.domain.model.AppCurrency
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BessDispatchReportMeta(
    val jobCode: String = "BESS-2026-01",
    val clientName: String = "Industrial Microgrid Client",
    val siteLocation: String = "Dhaka, Bangladesh",
    val contactEmail: String = "",
    val utilityTariffName: String = "TOU Peak/Off-Peak Commercial"
)

object BessDispatchPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "bess_peak_shaving.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun formatSummary(
        meta: BessDispatchReportMeta,
        input: BessDispatchInput,
        result: BessDispatchResult,
        currency: AppCurrency
    ): String = buildString {
        appendLine("BESS PEAK SHAVING & TARIFF DISPATCH REPORT [${meta.jobCode}]")
        appendLine("Client: ${meta.clientName} (${meta.siteLocation})")
        appendLine("System: Peak Load ${f0(input.peakLoadKw)} kW | Solar ${f0(input.solarKwp)} kWp | BESS ${f0(input.batteryCapacityKwh)} kWh / ${f0(input.maxPcsKw)} kW PCS")
        appendLine("Shave Target: ${f0(input.peakShavingLimitKw)} kW -> Demand ${f1(result.maxGridDemandBeforeKw)} kW reduced to ${f1(result.maxGridDemandAfterKw)} kW (-${f1(result.peakShavingReductionKw)} kW)")
        appendLine("TOU Tariff: Off-Peak ${f2(input.gridTariffOffPeakBdt)} / Peak ${f2(input.gridTariffPeakBdt)} / Export ${f2(input.exportTariffBdt)} ${currency.code}/kWh")
        appendLine("Savings: ${fMoney(result.monthlySavingsBdt)} ${currency.code}/mo (${fMoney(result.annualSavingsBdt)} ${currency.code}/yr) | Simple Payback: ${f1(result.simplePaybackYears)} yrs")
    }.trim()

    fun writePdf(
        context: Context,
        meta: BessDispatchReportMeta,
        input: BessDispatchInput,
        result: BessDispatchResult,
        currency: AppCurrency = AppCurrency.BDT,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "bess_dispatch_${meta.jobCode}.pdf")
        val doc = PdfDocument()

        val pageW = 595
        val pageH = 842
        val margin = 28f
        val contentW = pageW - margin * 2f

        val cNavy = Color.rgb(15, 23, 42)
        val cTeal = Color.rgb(15, 118, 110)
        val cTealSoft = Color.rgb(240, 253, 250)
        val cSlate = Color.rgb(71, 85, 105)
        val cCard = Color.rgb(248, 250, 252)
        val cZebra = Color.rgb(241, 245, 249)
        val cBorder = Color.rgb(203, 213, 225)
        val cGreen = Color.rgb(21, 128, 61)
        val cAmber = Color.rgb(180, 83, 9)

        val pHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pHdrSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(204, 251, 241); textSize = 8.4f }
        val pSec = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cTeal; textSize = 10.0f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cNavy; textSize = 8.6f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pBody = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cNavy; textSize = 8.3f }
        val pMono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cNavy; textSize = 8.1f; typeface = Typeface.MONOSPACE }
        val pMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cSlate; textSize = 7.6f }
        val pTblHdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 8.0f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pBorder = Paint().apply { color = cBorder; strokeWidth = 0.8f; style = Paint.Style.STROKE }

        val todayStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val compName = branding?.displayTitle("PERFECT SIMULATOR ENGINEERING") ?: "PERFECT SIMULATOR ENGINEERING"

        fun drawCompactTable(
            c: android.graphics.Canvas,
            startY: Float,
            title: String,
            headers: List<String>,
            widths: List<Float>,
            rows: List<List<String>>,
            rowH: Float = 17.5f
        ): Float {
            var y = startY
            c.drawText(title, margin, y, pSec)
            y += 6f
            c.drawRect(margin, y, margin + contentW, y + 19f, Paint().apply { color = cTeal })
            var hx = margin + 6f
            headers.forEachIndexed { idx, h ->
                c.drawText(h, hx, y + 12.5f, pTblHdrTxt)
                hx += contentW * widths[idx]
            }
            y += 19f
            rows.forEachIndexed { rIdx, cols ->
                if (rIdx % 2 == 1) c.drawRect(margin, y, margin + contentW, y + rowH, Paint().apply { color = cZebra })
                c.drawLine(margin, y + rowH, margin + contentW, y + rowH, Paint().apply { color = cBorder; strokeWidth = 0.6f })
                var rx = margin + 6f
                cols.forEachIndexed { idx, cell ->
                    val pt = if (idx == 0) pBold.apply { textSize = 8.0f } else pMono.apply { textSize = 7.8f }
                    c.drawText(cell.take(48), rx, y + rowH * 0.68f, pt)
                    rx += contentW * widths[idx]
                }
                pBold.textSize = 8.6f
                pMono.textSize = 8.1f
                y += rowH
            }
            c.drawRect(margin, startY + 6f, margin + contentW, y, pBorder)
            return y
        }

        // ─────────────────────────────────────────────────────────────────────
        // PAGE 1: EXECUTIVE KPI, SYSTEM SIZING & TOU TARIFF FINANCIAL SCHEDULE
        // ─────────────────────────────────────────────────────────────────────
        val p1 = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val c1 = p1.canvas
        c1.drawColor(Color.WHITE)

        val hdrH = 66f
        c1.drawRect(0f, 0f, pageW.toFloat(), hdrH, Paint().apply { color = cNavy })
        c1.drawRect(0f, hdrH - 4f, pageW.toFloat(), hdrH, Paint().apply { color = cTeal })

        var hdrTextX = margin
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val box = 44f
            c1.drawRoundRect(RectF(margin, 10f, margin + box, 10f + box), 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val sc = minOf((box - 6f) / logoBitmap.width, (box - 6f) / logoBitmap.height)
            val dw = logoBitmap.width * sc
            val dh = logoBitmap.height * sc
            c1.drawBitmap(logoBitmap, null, RectF(margin + (box - dw) / 2f, 10f + (box - dh) / 2f, margin + (box + dw) / 2f, 10f + (box + dh) / 2f), null)
            hdrTextX = margin + box + 12f
        }
        c1.drawText(compName.take(36), hdrTextX, 27f, pHdr)
        c1.drawText("BESS PEAK SHAVING & TOU TARIFF ENGINEERING REPORT", hdrTextX, 42f, pHdrSub)
        val contact = listOf(branding?.contactLine(), branding?.address).filter { !it.isNullOrBlank() }.joinToString(" • ")
        if (contact.isNotBlank()) c1.drawText(contact.take(78), hdrTextX, 54f, pMuted.apply { color = Color.rgb(148, 163, 184) })
        pMuted.color = cSlate

        var y1 = hdrH + 14f
        // Client & Job Strip
        c1.drawRoundRect(RectF(margin, y1, margin + contentW, y1 + 40f), 6f, 6f, Paint().apply { color = cCard })
        c1.drawRoundRect(RectF(margin, y1, margin + contentW, y1 + 40f), 6f, 6f, pBorder)
        c1.drawText("CLIENT: ${meta.clientName.take(40)}", margin + 10f, y1 + 15f, pBold)
        c1.drawText("SITE: ${meta.siteLocation.take(42)}  •  TARIFF: ${meta.utilityTariffName.take(28)}", margin + 10f, y1 + 30f, pMuted)
        val jobBadge = "JOB: ${meta.jobCode}  •  $todayStr"
        c1.drawText(jobBadge, margin + contentW - 10f - pMono.measureText(jobBadge), y1 + 15f, pMono)
        c1.drawText("SHEET 1 OF 2", margin + contentW - 10f - pMuted.measureText("SHEET 1 OF 2"), y1 + 30f, pMuted)

        y1 += 52f
        // 4 KPI Boxes
        val boxGap = 8f
        val kpiW = (contentW - boxGap * 3f) / 4f
        val kpiH = 54f
        val kpis = listOf(
            Triple("DEMAND BEFORE", "${f1(result.maxGridDemandBeforeKw)} kW", "Unshaved Grid Peak"),
            Triple("SHAVED DEMAND", "${f1(result.maxGridDemandAfterKw)} kW", "-${f1(result.peakShavingReductionKw)} kW shaved"),
            Triple("MONTHLY SAVINGS", "${fMoney(result.monthlySavingsBdt)} ${currency.code}", "${fMoney(result.annualSavingsBdt)} / yr"),
            Triple("SIMPLE PAYBACK", "${f1(result.simplePaybackYears)} yrs", "Capex ${fMoney(result.estCapexBdt)} ${currency.code}")
        )
        kpis.forEachIndexed { idx, (label, big, sub) ->
            val bx = margin + idx * (kpiW + boxGap)
            c1.drawRoundRect(RectF(bx, y1, bx + kpiW, y1 + kpiH), 6f, 6f, Paint().apply { color = cTealSoft })
            c1.drawRoundRect(RectF(bx, y1, bx + kpiW, y1 + kpiH), 6f, 6f, pBorder)
            c1.drawText(label, bx + 8f, y1 + 15f, pMuted.apply { textSize = 6.9f })
            c1.drawText(big.take(18), bx + 8f, y1 + 33f, pBold.apply { textSize = 11.2f; color = if (idx == 2) cGreen else cNavy })
            c1.drawText(sub.take(22), bx + 8f, y1 + 46f, pMuted)
        }
        pBold.textSize = 8.6f; pBold.color = cNavy; pMuted.textSize = 7.6f

        y1 += kpiH + 18f
        y1 = drawCompactTable(
            c1, y1,
            "1. MICROGRID, SOLAR PV & BESS SIZING PARAMETERS",
            listOf("Parameter", "Design Value", "Engineering Basis"),
            listOf(0.42f, 0.28f, 0.30f),
            listOf(
                listOf("Peak Facility Load", "${f1(input.peakLoadKw)} kW", "24h Industrial Profile"),
                listOf("Solar PV Array Rating", "${f1(input.solarKwp)} kWp", "${f1(result.dailySolarKwh.totalSolarKwh)} kWh/day"),
                listOf("BESS Energy Capacity", "${f1(input.batteryCapacityKwh)} kWh", "LiFePO4 Rack Storage"),
                listOf("Bi-Directional PCS Power", "${f1(input.maxPcsKw)} kW", "C-Rate ${f2(input.maxPcsKw / input.batteryCapacityKwh.coerceAtLeast(1.0))} C"),
                listOf("Peak Shaving Target Limit", "${f1(input.peakShavingLimitKw)} kW", "Utility Contract Demand"),
                listOf("Usable SoC Window / RTE", "${f0(input.minSocPercent)}% – ${f0(input.maxSocPercent)}%", "RTE ${f0(input.roundTripEfficiencyPct)}% AC-AC"),
                listOf("Daily Battery Throughput", "${f1(result.dailyBatteryThroughputKwh)} kWh/day", "${f2(result.dailyBatteryThroughputKwh / input.batteryCapacityKwh.coerceAtLeast(1.0))} cycles/day")
            )
        )

        y1 += 18f
        y1 = drawCompactTable(
            c1, y1,
            "2. UTILITY TOU TARIFF & MONTHLY FINANCIAL SCHEDULE (${currency.code})",
            listOf("Tariff / Economic Item", "Rate / Amount", "Basis & Impact"),
            listOf(0.42f, 0.28f, 0.30f),
            listOf(
                listOf("Off-Peak Grid Tariff", "${f2(input.gridTariffOffPeakBdt)} ${currency.code}/kWh", "Night & Midday Import"),
                listOf("Peak Grid Tariff (17:00–23:00)", "${f2(input.gridTariffPeakBdt)} ${currency.code}/kWh", "TOU Arbitrage Target"),
                listOf("Net-Metering Export Credit", "${f2(input.exportTariffBdt)} ${currency.code}/kWh", "${f1(result.dailySolarKwh.totalGridExportKwh)} kWh/day"),
                listOf("Demand Charge Rate", "${f1(input.demandChargePerKwBdt)} ${currency.code}/kW/mo", "${fMoney(result.demandChargeSavingsBdt)}/mo saved"),
                listOf("Monthly Utility Bill (No BESS)", "${fMoney(result.monthlyBillWithoutBessBdt)} ${currency.code}", "30-day Baseline"),
                listOf("Monthly Utility Bill (With BESS)", "${fMoney(result.monthlyBillWithBessBdt)} ${currency.code}", "Post-Peak Shaving"),
                listOf("Estimated Turnkey BESS Capex", "${fMoney(result.estCapexBdt)} ${currency.code}", "@ ${fMoney(input.batteryCapexPerKwhBdt)}/kWh"),
                listOf("Net Annual Tariff Savings", "${fMoney(result.annualSavingsBdt)} ${currency.code}/yr", "Payback ${f1(result.simplePaybackYears)} yrs")
            )
        )

        y1 += 18f
        c1.drawText("3. ENGINEERING DISPATCH NOTES & RECOMMENDATIONS", margin, y1, pSec)
        y1 += 8f
        val notesList = result.warnings.ifEmpty {
            listOf(
                "Peak shaving target (${f0(input.peakShavingLimitKw)} kW) is achieved cleanly without utility contract demand overrun.",
                "Excess solar generation charges BESS during midday, displacing evening peak tariff purchases."
            )
        }
        val boxH = (notesList.size * 16f + 16f).coerceAtLeast(44f)
        c1.drawRoundRect(RectF(margin, y1, margin + contentW, y1 + boxH), 6f, 6f, Paint().apply { color = cCard })
        c1.drawRoundRect(RectF(margin, y1, margin + contentW, y1 + boxH), 6f, 6f, pBorder)
        notesList.forEachIndexed { idx, w ->
            c1.drawText("• ${w.take(86)}", margin + 10f, y1 + 16f + idx * 15f, pBody)
        }

        val footer1 = CompanyBrandingStore.resolveFooterText(
            branding = branding,
            defaultDocTitle = "BESS Peak Shaving Report (${meta.jobCode}) • Page 1/2",
            fallbackAppLabel = "Perfect Simulator v${BuildConfig.VERSION_NAME}"
        )
        c1.drawLine(margin, pageH - 36f, pageW - margin, pageH - 36f, pBorder)
        c1.drawText(footer1.take(92), margin, pageH - 22f, pMuted)
        CompanyBrandingStore.drawPdfWatermark(c1, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        doc.finishPage(p1)

        // ─────────────────────────────────────────────────────────────────────
        // PAGE 2: COMPACT 24-HOUR HOURLY DISPATCH & SoC SCHEDULE TABLE
        // ─────────────────────────────────────────────────────────────────────
        val p2 = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 2).create())
        val c2 = p2.canvas
        c2.drawColor(Color.WHITE)

        c2.drawRect(0f, 0f, pageW.toFloat(), 48f, Paint().apply { color = cNavy })
        c2.drawRect(0f, 44f, pageW.toFloat(), 48f, Paint().apply { color = cTeal })
        c2.drawText("${compName.take(30)} — 24-HOUR BESS DISPATCH SCHEDULE", margin, 22f, pHdr.apply { textSize = 11.5f })
        c2.drawText("${meta.clientName.take(38)}  •  Job ${meta.jobCode}  •  Page 2 of 2", margin, 36f, pHdrSub)
        pHdr.textSize = 13.5f

        val rows24 = result.hourlyRecords.map { rec ->
            listOf(
                String.format(Locale.US, "%02d:00", rec.hour),
                "${f1(rec.loadKw)}",
                "${f1(rec.solarKw)}",
                "${f1(rec.netLoadBeforeBessKw)}",
                rec.bessAction,
                "${f1(rec.bessPowerKw)}",
                "${f1(rec.finalGridKw)}",
                "${f0(rec.socPercent)}%"
            )
        }
        val yAfter24 = drawCompactTable(
            c2, 64f,
            "4. HOURLY LOAD, SOLAR PV, BESS DISPATCH & STATE OF CHARGE (SoC)",
            listOf("Hour", "Load", "Solar", "Net kW", "Action", "BESS kW", "Grid kW", "SoC"),
            listOf(0.10f, 0.12f, 0.12f, 0.13f, 0.17f, 0.13f, 0.13f, 0.10f),
            rows24,
            rowH = 19.0f
        )

        val yTot = yAfter24 + 14f
        val yAfterTot = drawCompactTable(
            c2, yTot,
            "5. DAILY ENERGY BALANCE & GRID INTERCHANGE TOTALS",
            listOf("Energy Stream", "Daily Energy (kWh)", "Share / Operational Role"),
            listOf(0.42f, 0.24f, 0.34f),
            listOf(
                listOf("Total Facility Load", "${f1(result.dailySolarKwh.totalLoadKwh)} kWh", "Peak ${f1(result.maxGridDemandBeforeKw)} kW baseline"),
                listOf("Total Solar PV Generation", "${f1(result.dailySolarKwh.totalSolarKwh)} kWh", "Direct + BESS charging"),
                listOf("Daily Grid Import", "${f1(result.dailySolarKwh.totalGridImportKwh)} kWh", "Shaved Peak ${f1(result.maxGridDemandAfterKw)} kW"),
                listOf("Daily Grid Export", "${f1(result.dailySolarKwh.totalGridExportKwh)} kWh", "Excess PV to utility"),
                listOf("Daily BESS Throughput", "${f1(result.dailyBatteryThroughputKwh)} kWh", "Peak shaving & solar shifting")
            ),
            rowH = 17.0f
        )

        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = c2,
            x = margin,
            y = yAfterTot + 14f,
            width = contentW,
            engineerName = "",
            clientName = meta.clientName,
            dateStr = todayStr,
            branding = branding,
            accentColor = cTeal
        )

        val footer2 = CompanyBrandingStore.resolveFooterText(
            branding = branding,
            defaultDocTitle = "24-Hour BESS Schedule (${meta.jobCode}) • Page 2/2",
            fallbackAppLabel = "Perfect Simulator v${BuildConfig.VERSION_NAME}"
        )
        c2.drawLine(margin, pageH - 36f, pageW - margin, pageH - 36f, pBorder)
        c2.drawText(footer2.take(92), margin, pageH - 22f, pMuted)
        CompanyBrandingStore.drawPdfWatermark(c2, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        doc.finishPage(p2)

        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun sharePdf(
        context: Context,
        meta: BessDispatchReportMeta,
        input: BessDispatchInput,
        result: BessDispatchResult,
        currency: AppCurrency = AppCurrency.BDT
    ): Result<File> = runCatching {
        val file = writePdf(context, meta, input, result, currency)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BESS Peak Shaving Report [${meta.jobCode}] - ${meta.clientName}")
            putExtra(Intent.EXTRA_TEXT, formatSummary(meta, input, result, currency))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share BESS Peak Shaving PDF").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }

    fun shareEmailSummary(
        context: Context,
        meta: BessDispatchReportMeta,
        input: BessDispatchInput,
        result: BessDispatchResult,
        currency: AppCurrency
    ): Result<Unit> = runCatching {
        val subject = "BESS Peak Shaving & Tariff Summary [${meta.jobCode}] - ${meta.clientName}"
        val body = formatSummary(meta, input, result, currency)
        val recipient = meta.contactEmail.trim()
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(recipient)}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        }
        val chooser = if (emailIntent.resolveActivity(context.packageManager) != null) {
            Intent.createChooser(emailIntent, "Email BESS Summary")
        } else {
            Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }, "Share BESS Summary")
        }
        context.startActivity(chooser.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun f0(v: Double) = String.format(Locale.US, "%.0f", v)
    private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun f2(v: Double) = String.format(Locale.US, "%.2f", v)
    private fun fMoney(v: Double) = String.format(Locale.US, "%,.0f", v)
}
