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

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val primaryColor = Color.rgb(30, 64, 175)
        val textDark = Color.rgb(15, 23, 42)
        val textMuted = Color.rgb(71, 85, 105)
        val borderColor = Color.rgb(203, 213, 225)
        val panelBg = Color.rgb(248, 250, 252)

        val headerBgPaint = Paint().apply { color = primaryColor }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 20f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val headerMetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(219, 234, 254)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryColor
            textSize = 11.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textDark
            textSize = 9.8f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textMuted
            textSize = 8.8f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val linePaint = Paint().apply {
            color = borderColor
            strokeWidth = 1f
        }
        val panelPaint = Paint().apply { color = panelBg }

        // Top Banner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, headerBgPaint)
        canvas.drawText(payload.title.take(46), margin, 44f, titlePaint)
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        canvas.drawText(
            "Perfect Simulator v${BuildConfig.VERSION_NAME}  •  ${payload.category}  •  $timestamp",
            margin,
            68f,
            headerMetaPaint
        )

        var y = 118f

        // Overview section
        if (payload.subtitle.isNotBlank()) {
            canvas.drawText("SUMMARY", margin, y, sectionPaint)
            y += 15f
            y = drawWrappedText(canvas, payload.subtitle, margin, y, contentWidth, 14f, bodyPaint)
            y += 10f
            canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            y += 18f
        }

        // Formula block
        if (payload.formula.isNotBlank()) {
            canvas.drawText("KEY EQUATIONS", margin, y, sectionPaint)
            y += 10f
            val lines = wrapText(payload.formula, contentWidth - 20f, monoPaint)
            val boxHeight = (lines.size * 14f + 18f).coerceAtLeast(38f)
            canvas.drawRoundRect(margin, y, pageWidth - margin, y + boxHeight, 8f, 8f, panelPaint)
            var fy = y + 17f
            lines.forEach { ln ->
                canvas.drawText(ln, margin + 10f, fy, monoPaint)
                fy += 14f
            }
            y += boxHeight + 16f
        }

        // Key Parameters / Live Inputs & Results table
        if (payload.keyValues.isNotEmpty()) {
            canvas.drawText("LIVE INPUTS & RESULTS", margin, y, sectionPaint)
            y += 10f
            payload.keyValues.take(14).forEachIndexed { idx, (label, value) ->
                if (y > pageHeight - 230f && payload.chartSeries.isNotEmpty()) return@forEachIndexed
                if (y > pageHeight - 90f) return@forEachIndexed
                if (idx % 2 == 0) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 20f, panelPaint)
                }
                canvas.drawText(label.take(36), margin + 8f, y + 14f, bodyPaint)
                val valStr = value.take(44)
                val valWidth = monoPaint.measureText(valStr)
                canvas.drawText(valStr, pageWidth - margin - 8f - valWidth, y + 14f, monoPaint)
                y += 20f
            }
            y += 16f
        }

        // Optional Embedded Vector Chart
        val nonEmptySeries = payload.chartSeries.filter { it.points.size >= 2 }
        if (nonEmptySeries.isNotEmpty() && y < pageHeight - 190f) {
            canvas.drawText(payload.chartTitle.ifBlank { "RESPONSE CHART" }.uppercase(Locale.US), margin, y, sectionPaint)
            y += 10f
            val chartHeight = (pageHeight - y - 92f).coerceIn(120f, 185f)
            drawVectorChart(
                canvas = canvas,
                left = margin,
                top = y,
                width = contentWidth,
                height = chartHeight,
                series = nonEmptySeries,
                xLabel = payload.chartXLabel,
                yUnit = payload.chartYUnit,
                borderPaint = linePaint,
                bgPaint = panelPaint,
                labelPaint = mutedPaint
            )
            y += chartHeight + 22f
        }

        // Engineering notes
        if (payload.notes.isNotBlank() && y < pageHeight - 72f) {
            canvas.drawText("ENGINEERING NOTES", margin, y, sectionPaint)
            y += 14f
            drawWrappedText(canvas, payload.notes, margin, y, contentWidth, 13.5f, mutedPaint)
        }

        // Footer
        canvas.drawLine(margin, pageHeight - 44f, pageWidth - margin, pageHeight - 44f, linePaint)
        canvas.drawText(
            "Generated by Perfect Simulator v${BuildConfig.VERSION_NAME}",
            margin,
            pageHeight - 28f,
            mutedPaint
        )

        doc.finishPage(page)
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
        val padLeft = 44f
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

        // Horizontal gridlines + Y labels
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

        // Legend strip at top-left
        var lx = plotLeft
        val legendPaint = Paint(labelPaint).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }
        series.forEach { s ->
            val swatchPaint = Paint().apply { color = s.colorRgb; strokeWidth = 3f }
            canvas.drawLine(lx, top + 12f, lx + 12f, top + 12f, swatchPaint)
            legendPaint.color = s.colorRgb
            canvas.drawText(s.label, lx + 16f, top + 15f, legendPaint)
            lx += 24f + legendPaint.measureText(s.label)
        }

        // Traces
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

        // X Axis min/max/title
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

    private fun wrapText(text: String, maxWidth: Float, paint: Paint): List<String> {
        val result = mutableListOf<String>()
        text.split('\n').forEach { paragraph ->
            if (paragraph.isBlank()) {
                result.add("")
                return@forEach
            }
            var current = StringBuilder()
            paragraph.split(Regex("\\s+")).forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) result.add(current.toString())
                    current = StringBuilder(word)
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
