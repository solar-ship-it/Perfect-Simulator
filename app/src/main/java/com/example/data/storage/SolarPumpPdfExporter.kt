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
import com.example.domain.calculators.SolarPumpEngine.AffinityResult
import com.example.domain.calculators.SolarPumpEngine.HeadFlowResult
import com.example.domain.calculators.SolarPumpEngine.PvVfdPumpResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SolarPumpReportMeta(
    val jobCode: String = "PUMP-2026-01",
    val clientName: String = "Agricultural Irrigation Client",
    val siteLocation: String = "Bogura, Bangladesh",
    val contactEmail: String = "",
    val engineerName: String = "Design Solar Pump Engineer",
    val pipeDescription: String = "PVC / HDPE 63mm ID",
    val dailyVolumeM3: Double = 120.0,
    val pumpHoursPerDay: Double = 5.5
)

object SolarPumpPdfExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeFile(context: Context, name: String): File {
        val dir = exportDir(context).canonicalFile
        val clean = name.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "solar_pump_report.pdf" }
        val file = File(dir, clean).canonicalFile
        require(file.path.startsWith(dir.path + File.separator)) { "Unsafe export path" }
        return file
    }

    fun formatSummary(
        meta: SolarPumpReportMeta,
        headFlow: HeadFlowResult,
        pvVfd: PvVfdPumpResult,
        affinity: AffinityResult
    ): String = buildString {
        appendLine("SOLAR WATER PUMP & VFD MPPT SIZING REPORT [${meta.jobCode}]")
        appendLine("Client: ${meta.clientName} (${meta.siteLocation})")
        appendLine("Demand: ${f0(meta.dailyVolumeM3)} m³/day over ${f1(meta.pumpHoursPerDay)} h/day (${f1(headFlow.flowM3PerHr)} m³/h, ${f0(headFlow.flowLpm)} L/min)")
        appendLine("Head: TDH ${f1(headFlow.totalDynamicHeadM)} m (Static ${f1(headFlow.staticHeadM)} m + Friction ${f1(headFlow.frictionLossM + headFlow.fittingsLossM)} m) | Velocity ${f2(headFlow.flowVelocityMs)} m/s")
        appendLine("Pump Motor: ${f1(headFlow.recommendedMotorHp)} HP (${f2(headFlow.recommendedMotorKw)} kW) | Submersible Cable ${f1(headFlow.recommendedCableMm2)} mm² Cu")
        if (pvVfd.isValid) {
            appendLine("PV & VFD: ${pvVfd.seriesCount}s${pvVfd.parallelStrings}p (${pvVfd.moduleCount} mods, ${f2(pvVfd.recommendedPvKw)} kWp) -> ${f1(pvVfd.vfdRatedKw)} kW Solar VFD (Vmp ${f0(pvVfd.stringVmpV)}V / Cold Voc ${f0(pvVfd.stringVocColdV)}V)")
        }
        if (affinity.isValid) {
            appendLine("VFD Operating Point @ ${f0(affinity.activeFreqHz)} Hz: ${f1(affinity.flowAtFreqM3Hr)} m³/h, ${f1(affinity.headAtFreqM)} m head, ${f2(affinity.powerAtFreqKw)} kW (-${f0(affinity.powerSavingPct)}% power)")
        }
    }.trim()

    fun writePdf(
        context: Context,
        meta: SolarPumpReportMeta,
        headFlow: HeadFlowResult,
        pvVfd: PvVfdPumpResult,
        affinity: AffinityResult,
        branding: CompanyBrandingProfile? = CompanyBrandingStore.load(context),
        logoBitmap: Bitmap? = branding?.let { CompanyBrandingStore.loadLogoBitmap(context, it) }
    ): File {
        val file = safeFile(context, "solar_pump_vfd_${meta.jobCode}.pdf")
        val doc = PdfDocument()

        val pageW = 595
        val pageH = 842
        val margin = 30f
        val contentW = pageW - margin * 2f

        val cNavy = Color.rgb(15, 23, 42)
        val cTeal = Color.rgb(15, 118, 110)
        val cTealSoft = Color.rgb(240, 253, 250)
        val cSlate = Color.rgb(71, 85, 105)
        val cCard = Color.rgb(248, 250, 252)
        val cZebra = Color.rgb(241, 245, 249)
        val cBorder = Color.rgb(203, 213, 225)

        val pHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pHdrSub = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(204, 251, 241); textSize = 8.4f }
        val pSec = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cTeal; textSize = 9.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pBold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cNavy; textSize = 8.4f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pMono = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cNavy; textSize = 8.0f; typeface = Typeface.MONOSPACE }
        val pMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cSlate; textSize = 7.5f }
        val pTblHdrTxt = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 7.8f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        val pBorder = Paint().apply { color = cBorder; strokeWidth = 0.8f; style = Paint.Style.STROKE }

        val todayStr = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        val compName = branding?.displayTitle("SOLAR PUMPING ENGINEERING") ?: "SOLAR PUMPING ENGINEERING"

        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        // Banner
        val hdrH = 62f
        canvas.drawRect(0f, 0f, pageW.toFloat(), hdrH, Paint().apply { color = cNavy })
        canvas.drawRect(0f, hdrH - 4f, pageW.toFloat(), hdrH, Paint().apply { color = cTeal })

        var hdrX = margin
        if (logoBitmap != null && logoBitmap.width > 0 && logoBitmap.height > 0) {
            val box = 42f
            canvas.drawRoundRect(RectF(margin, 9f, margin + box, 9f + box), 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
            val sc = minOf((box - 6f) / logoBitmap.width, (box - 6f) / logoBitmap.height)
            val dw = logoBitmap.width * sc
            val dh = logoBitmap.height * sc
            canvas.drawBitmap(logoBitmap, null, RectF(margin + (box - dw) / 2f, 9f + (box - dh) / 2f, margin + (box + dw) / 2f, 9f + (box + dh) / 2f), null)
            hdrX = margin + box + 12f
        }
        canvas.drawText(compName.take(38), hdrX, 25f, pHdr)
        canvas.drawText("SOLAR WATER PUMP & VFD MPPT SIZING REPORT", hdrX, 39f, pHdrSub)
        val contactLine = listOf(branding?.contactLine(), branding?.address).filter { !it.isNullOrBlank() }.joinToString(" • ")
        if (contactLine.isNotBlank()) canvas.drawText(contactLine.take(78), hdrX, 51f, pMuted.apply { color = Color.rgb(148, 163, 184) })
        pMuted.color = cSlate

        var y = hdrH + 12f

        // Client Strip
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 36f), 6f, 6f, Paint().apply { color = cCard })
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 36f), 6f, 6f, pBorder)
        canvas.drawText("CLIENT: ${meta.clientName.take(40)}", margin + 10f, y + 14f, pBold)
        canvas.drawText("SITE: ${meta.siteLocation.take(36)}  •  PIPE: ${meta.pipeDescription.take(28)}", margin + 10f, y + 27f, pMuted)
        val badge = "JOB: ${meta.jobCode}  •  $todayStr"
        canvas.drawText(badge, margin + contentW - 10f - pMono.measureText(badge), y + 14f, pMono)
        y += 46f

        // 4 KPIs
        val boxGap = 8f
        val kpiW = (contentW - boxGap * 3f) / 4f
        val kpiH = 50f
        val kpis = listOf(
            Triple("TOTAL HEAD (TDH)", "${f1(headFlow.totalDynamicHeadM)} m", "Static ${f1(headFlow.staticHeadM)} m"),
            Triple("DESIGN FLOW", "${f1(headFlow.flowM3PerHr)} m³/h", "${f0(headFlow.flowLpm)} L/min"),
            Triple("MOTOR & VFD", "${f1(headFlow.recommendedMotorHp)} HP", "VFD ${f1(pvVfd.vfdRatedKw)} kW"),
            Triple("SOLAR PV ARRAY", "${f2(pvVfd.recommendedPvKw)} kWp", "${pvVfd.seriesCount}s${pvVfd.parallelStrings}p (${pvVfd.moduleCount} mods)")
        )
        kpis.forEachIndexed { idx, (lbl, big, sub) ->
            val bx = margin + idx * (kpiW + boxGap)
            canvas.drawRoundRect(RectF(bx, y, bx + kpiW, y + kpiH), 6f, 6f, Paint().apply { color = cTealSoft })
            canvas.drawRoundRect(RectF(bx, y, bx + kpiW, y + kpiH), 6f, 6f, pBorder)
            canvas.drawText(lbl, bx + 7f, y + 13f, pMuted.apply { textSize = 6.8f })
            canvas.drawText(big.take(16), bx + 7f, y + 30f, pBold.apply { textSize = 10.8f; color = cTeal })
            canvas.drawText(sub.take(22), bx + 7f, y + 42f, pMuted)
        }
        pBold.textSize = 8.4f; pBold.color = cNavy; pMuted.textSize = 7.5f
        y += kpiH + 14f

        fun drawTable(title: String, headers: List<String>, widths: List<Float>, rows: List<List<String>>, rowH: Float = 16f): Float {
            var cy = y
            canvas.drawText(title, margin, cy, pSec)
            cy += 5f
            canvas.drawRect(margin, cy, margin + contentW, cy + 17f, Paint().apply { color = cTeal })
            var hx = margin + 6f
            headers.forEachIndexed { idx, h ->
                canvas.drawText(h, hx, cy + 11.5f, pTblHdrTxt)
                hx += contentW * widths[idx]
            }
            cy += 17f
            rows.forEachIndexed { rIdx, cols ->
                if (rIdx % 2 == 1) canvas.drawRect(margin, cy, margin + contentW, cy + rowH, Paint().apply { color = cZebra })
                canvas.drawLine(margin, cy + rowH, margin + contentW, cy + rowH, Paint().apply { color = cBorder; strokeWidth = 0.6f })
                var rx = margin + 6f
                cols.forEachIndexed { idx, cell ->
                    val pt = if (idx == 0) pBold.apply { textSize = 7.8f } else pMono.apply { textSize = 7.6f }
                    canvas.drawText(cell.take(46), rx, cy + rowH * 0.68f, pt)
                    rx += contentW * widths[idx]
                }
                pBold.textSize = 8.4f; pMono.textSize = 8.0f
                cy += rowH
            }
            canvas.drawRect(margin, y + 5f, margin + contentW, cy, pBorder)
            y = cy
            return cy
        }

        drawTable(
            "1. HYDRAULIC HEAD LOSS & SUBMERSIBLE MOTOR SIZING",
            listOf("Hydraulic / Pump Parameter", "Design Value", "Engineering Basis"),
            listOf(0.42f, 0.27f, 0.31f),
            listOf(
                listOf("Daily Water Requirement", "${f0(meta.dailyVolumeM3)} m³/day", "${f1(meta.pumpHoursPerDay)} peak sun hrs/day"),
                listOf("Static + Drawdown + Tank Head", "${f1(headFlow.staticHeadM)} m", "Vertical Elevation"),
                listOf("Pipe Friction + Fittings Loss", "${f2(headFlow.frictionLossM + headFlow.fittingsLossM)} m", "Hazen-Williams (${meta.pipeDescription.take(18)})"),
                listOf("Total Dynamic Head (TDH)", "${f1(headFlow.totalDynamicHeadM)} m", "Velocity ${f2(headFlow.flowVelocityMs)} m/s"),
                listOf("Hydraulic / Shaft / Input Power", "${f2(headFlow.hydraulicPowerKw)} / ${f2(headFlow.motorShaftKw)} / ${f2(headFlow.motorInputKw)} kW", "Pump & Motor Eff."),
                listOf("Selected Motor & Drop Cable", "${f1(headFlow.recommendedMotorHp)} HP (${f2(headFlow.recommendedMotorKw)} kW)", "3C/4C × ${f1(headFlow.recommendedCableMm2)} mm² Cu")
            )
        )

        y += 12f
        drawTable(
            "2. PV ARRAY STRINGING & MPPT SOLAR PUMP VFD MATCHING",
            listOf("Electrical / VFD Parameter", "Design Value", "Verification / Notes"),
            listOf(0.42f, 0.27f, 0.31f),
            listOf(
                listOf("PV Array Layout (Ns × Np)", "${pvVfd.seriesCount}s × ${pvVfd.parallelStrings}p (${pvVfd.moduleCount} mods)", "${f2(pvVfd.recommendedPvKw)} kWp (DC/AC ${f2(pvVfd.dcAcOversizeRatio)})"),
                listOf("String Operating Vmp / Cold Voc", "${f0(pvVfd.stringVmpV)} Vmp / ${f0(pvVfd.stringVocColdV)} Voc", "Within 800–850VDC VFD Limit"),
                listOf("Solar Pump VFD Rating & FLA", "${f1(pvVfd.vfdRatedKw)} kW VFD (${f1(pvVfd.motorFlaA)} A)", "MPPT Start ≥ ${f0(pvVfd.minStartFreqHz)} Hz")
            )
        )

        y += 12f
        val targetFreqs = listOf(30.0, 35.0, 40.0, 45.0, 50.0)
        val affinityRows = targetFreqs.map { fHz ->
            val pt = affinity.curve.minByOrNull { kotlin.math.abs(it.freqHz - fHz) }
            if (pt != null) {
                listOf(
                    "${f0(pt.freqHz)} Hz (${f0(pt.flowPct)}%)",
                    "${f1(pt.flowM3Hr)} m³/h",
                    "${f1(pt.headM)} m",
                    "${f2(pt.powerKw)} kW (${f0(pt.powerPct)}%)"
                )
            } else {
                listOf("${f0(fHz)} Hz", "-", "-", "-")
            }
        }
        drawTable(
            "3. PUMP AFFINITY CURVE SCHEDULE (Q ∝ f, H ∝ f², P ∝ f³)",
            listOf("VFD Frequency", "Flow Rate (Q)", "Dynamic Head (H)", "Motor Power (P)"),
            listOf(0.26f, 0.24f, 0.23f, 0.27f),
            affinityRows,
            rowH = 15f
        )

        y += 12f
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 32f), 5f, 5f, Paint().apply { color = cCard })
        canvas.drawRoundRect(RectF(margin, y, margin + contentW, y + 32f), 5f, 5f, pBorder)
        canvas.drawText("NOTES: ${headFlow.velocityAdvice.take(86)}", margin + 8f, y + 13f, pMuted)
        canvas.drawText("VFD: ${pvVfd.advice.take(88)}", margin + 8f, y + 25f, pMuted)

        y += 42f
        CompanyBrandingStore.drawSignatureAcceptanceBlock(
            canvas = canvas,
            x = margin,
            y = y,
            width = contentW,
            engineerName = meta.engineerName,
            clientName = meta.clientName,
            dateStr = todayStr,
            branding = branding,
            accentColor = cTeal
        )

        val footerText = CompanyBrandingStore.resolveFooterText(
            branding = branding,
            defaultDocTitle = "Solar Pump & VFD MPPT Report (${meta.jobCode})",
            fallbackAppLabel = "Perfect Simulator v${BuildConfig.VERSION_NAME}"
        )
        canvas.drawLine(margin, pageH - 34f, pageW - margin, pageH - 34f, pBorder)
        canvas.drawText(footerText.take(92), margin, pageH - 20f, pMuted)
        CompanyBrandingStore.drawPdfWatermark(canvas, pageW.toFloat(), pageH.toFloat(), branding, logoBitmap)
        doc.finishPage(page)

        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun sharePdf(
        context: Context,
        meta: SolarPumpReportMeta,
        headFlow: HeadFlowResult,
        pvVfd: PvVfdPumpResult,
        affinity: AffinityResult
    ): Result<File> = runCatching {
        val file = writePdf(context, meta, headFlow, pvVfd, affinity)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Solar Pump & VFD Sizing Report [${meta.jobCode}] - ${meta.clientName}")
            putExtra(Intent.EXTRA_TEXT, formatSummary(meta, headFlow, pvVfd, affinity))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Solar Pump PDF Report").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
        file
    }

    fun shareEmailSummary(
        context: Context,
        meta: SolarPumpReportMeta,
        headFlow: HeadFlowResult,
        pvVfd: PvVfdPumpResult,
        affinity: AffinityResult
    ): Result<Unit> = runCatching {
        val subject = "Solar Pump & VFD Sizing [${meta.jobCode}] - ${meta.clientName}"
        val body = formatSummary(meta, headFlow, pvVfd, affinity)
        val recipient = meta.contactEmail.trim()
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(recipient)}")
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (recipient.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
        }
        val chooser = if (emailIntent.resolveActivity(context.packageManager) != null) {
            Intent.createChooser(emailIntent, "Email Solar Pump Report")
        } else {
            Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
            }, "Share Solar Pump Report")
        }
        context.startActivity(chooser.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
    }

    private fun f0(v: Double) = String.format(Locale.US, "%.0f", v)
    private fun f1(v: Double) = String.format(Locale.US, "%.1f", v)
    private fun f2(v: Double) = String.format(Locale.US, "%.2f", v)
}
