package com.example.data.storage

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.example.BuildConfig
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LabChartSeries(
    val label: String,
    val colorRgb: Int,
    val points: List<Pair<Double, Double>>
)

data class LabReportPayload(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String = "",
    val formula: String = "",
    val notes: String = "",
    val keyValues: List<Pair<String, String>> = emptyList(),
    val chartTitle: String = "",
    val chartXLabel: String = "",
    val chartYUnit: String = "",
    val chartSeries: List<LabChartSeries> = emptyList()
)

object LabReportExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun confinedFile(context: Context, rawName: String): File {
        val dir = exportDir(context).canonicalFile
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "export" }
        val target = File(dir, safeName).canonicalFile
        require(target.path.startsWith(dir.path + File.separator)) {
            "Export path escapes app export sandbox"
        }
        return target
    }

    fun writeLabPdf(context: Context, payload: LabReportPayload): File {
        val safeId = payload.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40).ifBlank { "lab" }
        val file = confinedFile(context, "lab_report_${safeId}.pdf")

        val doc = PdfDocument()
        val pageWidth = 595 // A4 portrait @ 72 dpi
        val pageHeight = 842
        val margin = 40f
        val contentWidth = pageWidth - margin * 2f
        val footerTop = pageHeight - 46f
        val bodyBottomLimit = footerTop - 16f

        val primaryColor = Color.rgb(30, 64, 175)
        val accentColor = Color.rgb(14, 165, 233)
        val textDark = Color.rgb(15, 23, 42)
        val textMuted = Color.rgb(71, 85, 105)
        val borderColor = Color.rgb(203, 213, 225)
        val panelBg = Color.rgb(248, 250, 252)
        val zebraBg = Color.rgb(241, 245, 249)

        val headerBgPaint = Paint().apply { color = primaryColor }
        val accentStripePaint = Paint().apply { color = accentColor }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val contTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 9.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val labelBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 9.0f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 8.4f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val linePaint = Paint().apply {
            color = borderColor
            strokeWidth = 0.9f
        }
        val panelPaint = Paint().apply { color = panelBg }
        val zebraPaint = Paint().apply { color = zebraBg }

        val branding = CompanyBrandingStore.load(context)
        val logoBitmap = CompanyBrandingStore.loadLogoBitmap(context, branding)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        var pageNum = 1
        var currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = currentPage.canvas

        fun drawFooter(pCanvas: android.graphics.Canvas, pNum: Int) {
            CompanyBrandingStore.drawPdfWatermark(pCanvas, pageWidth.toFloat(), pageHeight.toFloat(), branding, logoBitmap)
            pCanvas.drawLine(margin, footerTop, pageWidth - margin, footerTop, linePaint)
            val footerLeft = CompanyBrandingStore.resolveFooterText(
                branding = branding,
                defaultDocTitle = payload.category,
                fallbackAppLabel = "Generated by Perfect Simulator v${BuildConfig.VERSION_NAME}"
            )
            pCanvas.drawText(
                footerLeft.take(86),
                margin,
                footerTop + 16f,
                mutedPaint
            )
            val pageText = "Page $pNum"
            pCanvas.drawText(pageText, pageWidth - margin - mutedPaint.measureText(pageText), footerTop + 16f, mutedPaint)
        }

        fun startContinuationPage(): Float {
            drawFooter(canvas, pageNum)
            doc.finishPage(currentPage)
            pageNum++
            currentPage = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = currentPage.canvas
            canvas.drawRect(0f, 0f, pageWidth.toFloat(), 40f, headerBgPaint)
            canvas.drawRect(0f, 40f, pageWidth.toFloat(), 43f, accentStripePaint)
            canvas.drawText(payload.title.take(58), margin, 25f, contTitlePaint)
            val meta = payload.category
            canvas.drawText(meta, pageWidth - margin - headerMetaPaint.measureText(meta), 25f, headerMetaPaint)
            return 66f
        }

        // First page wrapped hero header banner
        val titleLines = wrapText(payload.title, contentWidth, titlePaint).take(2)
        val bannerHeight = 56f + titleLines.size * 22f
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), bannerHeight, headerBgPaint)
        canvas.drawRect(0f, bannerHeight, pageWidth.toFloat(), bannerHeight + 4f, accentStripePaint)
        var hy = 34f
        titleLines.forEach { ln ->
            canvas.drawText(ln, margin, hy, titlePaint)
            hy += 22f
        }
        canvas.drawText(
            "Perfect Simulator v${BuildConfig.VERSION_NAME}  •  ${payload.category}  •  $timestamp",
            margin,
            bannerHeight - 14f,
            headerMetaPaint
        )

        var y = bannerHeight + 28f

        // Overview section
        if (payload.subtitle.isNotBlank()) {
            canvas.drawText("SUMMARY", margin, y, sectionPaint)
            y += 14f
            y = drawWrappedText(canvas, payload.subtitle, margin, y, contentWidth, 13.5f, bodyPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f
        }

        // Formula block
        if (payload.formula.isNotBlank()) {
            val lines = wrapText(payload.formula, contentWidth - 22f, monoPaint)
            val boxHeight = (lines.size * 13.5f + 18f).coerceAtLeast(36f)
            if (y + boxHeight + 22f > bodyBottomLimit) {
                y = startContinuationPage()
            }
            canvas.drawText("KEY EQUATIONS", margin, y, sectionPaint)
            y += 8f
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + boxHeight, 7f, 7f, panelPaint)
            canvas.drawRoundRect(
                margin, y, pageWidth - margin, y + boxHeight, 7f, 7f,
                Paint(linePaint).apply { style = Paint.Style.STROKE }
            )
            var fy = y + 16f
            lines.forEach { ln ->
                canvas.drawText(ln, margin + 11f, fy, monoPaint)
                fy += 13.5f
            }
            y += boxHeight + 18f
        }

        // Live Inputs & Results table with wrapped values + multi-page overflow
        if (payload.keyValues.isNotEmpty()) {
            val keyColW = contentWidth * 0.36f
            val valColX = margin + keyColW + 12f
            val valColW = contentWidth - keyColW - 20f

            if (y + 38f > bodyBottomLimit) {
                y = startContinuationPage()
            }
            canvas.drawText("LIVE INPUTS & RESULTS", margin, y, sectionPaint)
            y += 8f

            payload.keyValues.forEachIndexed { idx, (label, value) ->
                val lblLines = wrapText(label, keyColW - 10f, labelBoldPaint)
                val valLines = wrapText(value, valColW, monoPaint)
                val rowLines = maxOf(lblLines.size, valLines.size).coerceAtLeast(1)
                val rowH = rowLines * 13f + 8f

                if (y + rowH > bodyBottomLimit) {
                    y = startContinuationPage()
                    canvas.drawText("LIVE INPUTS & RESULTS (CONT.)", margin, y, sectionPaint)
                    y += 8f
                }

                canvas.drawRect(margin, y, pageWidth - margin, y + rowH, if (idx % 2 == 0) zebraPaint else panelPaint)
                var ly = y + 13.5f
                lblLines.forEach { ln ->
                    canvas.drawText(ln, margin + 8f, ly, labelBoldPaint)
                    ly += 13f
                }
                var vy = y + 13.5f
                valLines.forEach { ln ->
                    val lineW = monoPaint.measureText(ln)
                    val vx = if (valLines.size == 1 && lineW < valColW) pageWidth - margin - 8f - lineW else valColX
                    canvas.drawText(ln, vx, vy, monoPaint)
                    vy += 13f
                }
                y += rowH
            }
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f
        }

        // Optional Embedded Vector Chart
        val nonEmptySeries = payload.chartSeries.filter { it.points.size >= 2 }
        if (nonEmptySeries.isNotEmpty()) {
            val desiredChartH = 180f
            if (y + desiredChartH + 30f > bodyBottomLimit) {
                y = startContinuationPage()
            }
            canvas.drawText(payload.chartTitle.ifBlank { "RESPONSE CHART" }.uppercase(Locale.US), margin, y, sectionPaint)
            y += 9f
            drawVectorChart(
                canvas = canvas,
                left = margin,
                top = y,
                width = contentWidth,
                height = desiredChartH,
                series = nonEmptySeries,
                xLabel = payload.chartXLabel,
                yUnit = payload.chartYUnit,
                borderPaint = linePaint,
                bgPaint = panelPaint,
                labelPaint = mutedPaint
            )
            y += desiredChartH + 20f
        }

        // Engineering notes
        if (payload.notes.isNotBlank()) {
            val noteLines = wrapText(payload.notes, contentWidth, mutedPaint)
            val noteH = 18f + noteLines.size * 12.5f
            if (y + noteH > bodyBottomLimit) {
                y = startContinuationPage()
            }
            canvas.drawText("ENGINEERING NOTES", margin, y, sectionPaint)
            y += 13f
            noteLines.forEach { ln ->
                canvas.drawText(ln, margin, y, mutedPaint)
                y += 12.5f
            }
        }

        drawFooter(canvas, pageNum)
        doc.finishPage(currentPage)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    private fun drawVectorChart(
        canvas: android.graphics.Canvas,
        left: Float,
        top: Float,
        width: Float,
        height: Float,
        series: List<LabChartSeries>,
        xLabel: String,
        yUnit: String,
        borderPaint: Paint,
        bgPaint: Paint,
        labelPaint: Paint
    ) {
        val padLeft = 48f
        val padRight = 14f
        val padTop = 22f
        val padBottom = 24f
        val plotLeft = left + padLeft
        val plotRight = left + width - padRight
        val plotTop = top + padTop
        val plotBottom = top + height - padBottom
        val plotW = (plotRight - plotLeft).coerceAtLeast(10f)
        val plotH = (plotBottom - plotTop).coerceAtLeast(10f)

        canvas.drawRoundRect(left, top, left + width, top + height, 8f, 8f, bgPaint)
        canvas.drawRoundRect(left, top, left + width, top + height, 8f, 8f, Paint(borderPaint).apply { style = Paint.Style.STROKE })

        val allPts = series.flatMap { it.points }
        val minX = allPts.minOf { it.first }
        val maxX = allPts.maxOf { it.first }.let { if (it <= minX) minX + 1.0 else it }
        val rawMinY = allPts.minOf { it.second }
        val rawMaxY = allPts.maxOf { it.second }
        val spanY = (rawMaxY - rawMinY).let { if (it < 1e-9) 1.0 else it }
        val minY = rawMinY - spanY * 0.08
        val maxY = rawMaxY + spanY * 0.08

        val gridPaint = Paint().apply {
            color = Color.rgb(226, 232, 240)
            strokeWidth = 0.8f
        }
        for (i in 0..4) {
            val frac = i / 4f
            val py = plotTop + plotH * frac
            canvas.drawLine(plotLeft, py, plotRight, py, gridPaint)
            val yVal = maxY - (maxY - minY) * frac
            val lbl = String.format(Locale.US, "%.1f%s", yVal, yUnit)
            canvas.drawText(lbl, left + 6f, py + 3f, labelPaint)
        }
        canvas.drawLine(plotLeft, plotTop, plotLeft, plotBottom, borderPaint)
        canvas.drawLine(plotLeft, plotBottom, plotRight, plotBottom, borderPaint)

        var lx = plotLeft
        val legendPaint = Paint(labelPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        series.forEach { s ->
            val swatchPaint = Paint().apply { color = s.colorRgb; strokeWidth = 3f }
            canvas.drawLine(lx, top + 12f, lx + 12f, top + 12f, swatchPaint)
            legendPaint.color = s.colorRgb
            canvas.drawText(s.label, lx + 16f, top + 15f, legendPaint)
            lx += 24f + legendPaint.measureText(s.label)
        }

        series.forEach { s ->
            val tracePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = s.colorRgb
                strokeWidth = 2f
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val path = Path()
            s.points.forEachIndexed { idx, (xv, yv) ->
                val px = plotLeft + (((xv - minX) / (maxX - minX)).toFloat().coerceIn(0f, 1f)) * plotW
                val py = plotBottom - (((yv - minY) / (maxY - minY)).toFloat().coerceIn(0f, 1f)) * plotH
                if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            canvas.drawPath(path, tracePaint)
        }

        canvas.drawText(String.format(Locale.US, "%.2g", minX), plotLeft, plotBottom + 14f, labelPaint)
        val maxXStr = String.format(Locale.US, "%.2g", maxX)
        canvas.drawText(maxXStr, plotRight - labelPaint.measureText(maxXStr), plotBottom + 14f, labelPaint)
        if (xLabel.isNotBlank()) {
            val midX = plotLeft + plotW / 2f - labelPaint.measureText(xLabel) / 2f
            canvas.drawText(xLabel, midX, plotBottom + 14f, labelPaint)
        }
    }

    fun shareLabPdf(context: Context, payload: LabReportPayload): Result<File> = runCatching {
        val file = writeLabPdf(context, payload)
        shareFile(context, file, "application/pdf", "${payload.title} — Lab Report", payload.subtitle)
        file
    }

    fun writeAndShareTouchstoneS2p(
        context: Context,
        fileBaseName: String,
        title: String,
        s2pContent: String
    ): Result<File> = runCatching {
        val file = confinedFile(context, "${fileBaseName}.s2p")
        file.writeText(s2pContent)
        shareFile(context, file, "text/plain", "$title (.s2p)", "Touchstone 1.0 S-parameter export from Perfect Simulator")
        file
    }

    private fun shareFile(
        context: Context,
        file: File,
        mimeType: String,
        subject: String,
        bodyText: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            if (bodyText.isNotBlank()) putExtra(Intent.EXTRA_TEXT, bodyText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share $subject").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    /**
     * Wraps text by word and hard-breaks single long tokens (e.g. expanded IPv6, binary strings,
     * reverse DNS pointers) so content never clips outside PDF column bounds.
     */
    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val safeW = maxWidth.coerceAtLeast(24f)
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
                return@forEach
            }
            var current = StringBuilder()
            paragraph.split(Regex("\\s+")).forEach { word ->
                if (paint.measureText(word) > safeW) {
                    if (current.isNotEmpty()) {
                        result.add(current.toString())
                        current = StringBuilder()
                    }
                    var chunk = StringBuilder()
                    word.forEach { ch ->
                        val next = chunk.toString() + ch
                        if (paint.measureText(next) <= safeW || chunk.isEmpty()) {
                            chunk.append(ch)
                        } else {
                            result.add(chunk.toString())
                            chunk = StringBuilder(ch.toString())
                        }
                    }
                    if (chunk.isNotEmpty()) result.add(chunk.toString())
                } else {
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (paint.measureText(candidate) <= safeW) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) result.add(current.toString())
                        current = StringBuilder(word)
                    }
                }
            }
            if (current.isNotEmpty()) result.add(current.toString())
        }
        return result
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        var y = startY
        wrapText(text, maxWidth, paint).forEach { line ->
            canvas.drawText(line, x, y, paint)
            y += lineHeight
        }
        return y
    }
}
