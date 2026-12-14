package com.example.data.storage

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.BuildConfig
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.ConnectivityEngine
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedExportResult(
    val fileName: String,
    val displayLocation: String,
    val uri: Uri? = null,
    val cacheFile: File? = null
)

object ProjectSerialization {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val projectAdapter by lazy { moshi.adapter(CircuitProject::class.java).indent("  ") }
    private val presetAdapter by lazy { moshi.adapter(CustomComponentPreset::class.java) }

    private const val MAX_IMPORT_JSON_BYTES = 2 * 1024 * 1024

    fun toJson(project: CircuitProject): String = projectAdapter.toJson(project)

    fun fromJson(jsonStr: String): CircuitProject {
        require(jsonStr.length <= MAX_IMPORT_JSON_BYTES) {
            "Project JSON exceeds maximum allowed size (${MAX_IMPORT_JSON_BYTES / 1024} KB)"
        }
        val parsed = projectAdapter.fromJson(jsonStr)
            ?: throw IllegalArgumentException("Invalid project JSON")
        require(parsed.components.size <= 500 && parsed.wires.size <= 2000) {
            "Project exceeds safe complexity bounds"
        }
        return parsed.copy(
            name = parsed.name.trim().ifBlank { "Imported Circuit" }.take(80),
            folder = parsed.folder.trim().ifBlank { "Imported" }.take(40)
        )
    }

    fun presetToJson(p: CustomComponentPreset): String = presetAdapter.toJson(p)

    fun presetFromJson(jsonStr: String): CustomComponentPreset {
        require(jsonStr.length <= 256 * 1024) { "Preset JSON too large" }
        return presetAdapter.fromJson(jsonStr) ?: throw IllegalArgumentException("Invalid preset JSON")
    }
}

object ReportExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun safeProjectName(project: CircuitProject): String =
        project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").trim('_').take(48).ifBlank { "circuit" }

    private fun confinedExportFile(context: Context, fileName: String): File {
        val dir = exportDir(context).canonicalFile
        val cleanName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val target = File(dir, cleanName).canonicalFile
        require(target.path.startsWith(dir.path + File.separator)) {
            "Export path escapes app export sandbox"
        }
        return target
    }

    internal fun sanitizeCsvCell(value: String): String {
        val safe = if (value.isNotEmpty() && value[0] in charArrayOf('=', '+', '-', '@', '\t', '\r')) {
            "'$value"
        } else {
            value
        }
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n')) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }

    fun exportProjectFile(context: Context, project: CircuitProject): File {
        val file = confinedExportFile(context, "${safeProjectName(project)}.psim.json")
        file.writeText(ProjectSerialization.toJson(project))
        return file
    }

    fun exportWaveformCsv(context: Context, project: CircuitProject, result: SimulationResult?): File {
        val file = confinedExportFile(context, "${safeProjectName(project)}_waveforms.csv")
        val sb = StringBuilder()
        if (result == null || result.timeSeries.isEmpty()) {
            sb.appendLine("Component,RefDes,Voltage_V,Current_A,Power_W")
            result?.telemetry?.values?.forEach { t ->
                sb.appendLine("${sanitizeCsvCell(t.instanceId)},${sanitizeCsvCell(t.refDes)},${t.voltageDropV},${t.currentA},${t.powerWatts}")
            }
        } else {
            val nodes = (1..result.netlist.nodeCount).toList()
            val comps = project.components
            sb.append("time_s")
            nodes.forEach { n -> sb.append(",V_node$n") }
            comps.forEach { c -> sb.append(",${sanitizeCsvCell("I_${c.refDes}")}") }
            sb.appendLine()
            result.timeSeries.forEach { s ->
                sb.append(String.format(Locale.US, "%.6f", s.timeSec))
                nodes.forEach { n -> sb.append(String.format(Locale.US, ",%.5f", s.nodeVoltages[n] ?: 0.0)) }
                comps.forEach { c -> sb.append(String.format(Locale.US, ",%.6f", s.branchCurrents[c.instanceId] ?: 0.0)) }
                sb.appendLine()
            }
        }
        file.writeText(sb.toString())
        return file
    }

    fun renderFullSchematicPngBitmap(
        project: CircuitProject,
        result: SimulationResult? = null,
        sheetId: String = "main",
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ): Bitmap {
        val width = 2400
        val height = 1720
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val pal = ExportPalette.forStyle(style)
        canvas.drawColor(pal.background)

        // Top 78%: Full schematic with symbols, orthogonal wires, pins, parameters, telemetry & title block
        DiagramExportRenderer.drawSchematicSheet(
            canvas = canvas,
            project = project,
            sheetId = sheetId,
            result = result,
            bounds = RectF(0f, 0f, width.toFloat(), 1344f),
            exportStyle = style,
            includeTitleBlock = true
        )

        // Bottom 22%: 3-column engineering BOM, Node Voltages, and Telemetry Details
        drawPngDetailsFooter(canvas, project, sheetId, result, pal, width.toFloat(), 1352f, height - 16f)
        return bmp
    }

    fun writeSchematicPngToStream(
        out: OutputStream,
        project: CircuitProject,
        result: SimulationResult? = null,
        sheetId: String = "main",
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ) {
        val bmp = renderFullSchematicPngBitmap(project, result, sheetId, style)
        try {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        } finally {
            bmp.recycle()
        }
    }

    fun exportSchematicPng(
        context: Context,
        project: CircuitProject,
        result: SimulationResult? = null,
        sheetId: String = "main",
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ): File {
        val file = confinedExportFile(context, "${safeProjectName(project)}_diagram.png")
        FileOutputStream(file).use { out ->
            writeSchematicPngToStream(out, project, result, sheetId, style)
        }
        return file
    }

    fun writePdfReportToStream(
        out: OutputStream,
        project: CircuitProject,
        result: SimulationResult? = null,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ) {
        val doc = PdfDocument()
        try {
            var pageNum = 1
            val activeSheets = project.sheets.filter { s ->
                project.components.any { it.sheetId == s.id }
            }.ifEmpty { listOf(project.sheets.firstOrNull() ?: CircuitSheet("main", "Main Sheet")) }

            // 1. High-resolution Vector Landscape Schematic Page(s)
            activeSheets.forEach { sheet ->
                val pageInfo = PdfDocument.PageInfo.Builder(842, 595, pageNum++).create()
                val page = doc.startPage(pageInfo)
                DiagramExportRenderer.drawSchematicSheet(
                    canvas = page.canvas,
                    project = project,
                    sheetId = sheet.id,
                    result = result,
                    bounds = RectF(0f, 0f, 842f, 595f),
                    exportStyle = style,
                    includeTitleBlock = true
                )
                doc.finishPage(page)
            }

            // 2. Paginated A4 Portrait Engineering Report Pages (All BOM, Params, Nets, Telemetry, DRC)
            val margin = 34f
            val pageW = 595f
            val pageH = 842f
            val maxY = pageH - 42f
            val pal = ExportPalette.forStyle(DiagramExportStyle.PRINT_LIGHT)

            val h1Paint = Paint().apply {
                color = Color.rgb(15, 23, 42)
                textSize = 15f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val h2Paint = Paint().apply {
                color = pal.accent
                textSize = 11.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                isAntiAlias = true
            }
            val bodyPaint = Paint().apply {
                color = Color.rgb(30, 41, 59)
                textSize = 8.6f
                typeface = Typeface.MONOSPACE
                isAntiAlias = true
            }
            val subPaint = Paint().apply {
                color = Color.rgb(71, 85, 105)
                textSize = 8.2f
                typeface = Typeface.SANS_SERIF
                isAntiAlias = true
            }
            val rulePaint = Paint().apply {
                color = Color.rgb(203, 213, 225)
                strokeWidth = 0.8f
            }

            var currentPage: PdfDocument.Page? = null
            var canvas: Canvas? = null
            var y = 0f

            fun startPortraitPage(continuation: Boolean) {
                currentPage?.let { doc.finishPage(it) }
                val info = PdfDocument.PageInfo.Builder(595, 842, pageNum).create()
                val p = doc.startPage(info)
                currentPage = p
                canvas = p.canvas
                p.canvas.drawColor(Color.WHITE)

                val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                val title = if (continuation) "${project.name} — Engineering Details (Cont.)" else "${project.name} — Full Engineering Specification"
                p.canvas.drawText(title, margin, 34f, h1Paint)
                p.canvas.drawText("Perfect Simulator v${BuildConfig.VERSION_NAME}  |  Standard: ${project.symbolStandard.label}  |  $dateStr  |  Page $pageNum", margin, 48f, subPaint)
                p.canvas.drawLine(margin, 55f, pageW - margin, 55f, rulePaint)
                pageNum++
                y = 72f
            }

            fun ensureSpace(needed: Float) {
                if (currentPage == null || y + needed > maxY) {
                    startPortraitPage(continuation = currentPage != null)
                }
            }

            fun drawWrappedText(text: String, x: Float, maxChars: Int, paint: Paint, lineH: Float) {
                var remaining = text
                while (remaining.isNotEmpty()) {
                    ensureSpace(lineH)
                    val chunk = if (remaining.length <= maxChars) remaining else {
                        val splitAt = remaining.lastIndexOf(' ', maxChars).let { if (it > maxChars / 2) it else maxChars }
                        remaining.substring(0, splitAt).trimEnd()
                    }
                    canvas?.drawText(chunk, x, y, paint)
                    y += lineH
                    remaining = remaining.drop(chunk.length).trimStart()
                }
            }

            startPortraitPage(continuation = false)

            // Section 1: Project & Simulation Summary
            canvas?.drawText("1. Project & Simulation Overview", margin, y, h2Paint)
            y += 14f
            if (project.description.isNotBlank()) {
                drawWrappedText("Description: ${project.description}", margin + 4f, 108, subPaint, 11.5f)
            }
            val compiled = result?.netlist ?: ConnectivityEngine.compile(project)
            canvas?.drawText(
                "Category: ${project.folder}  |  Sheets: ${project.sheets.size}  |  Components: ${project.components.size}  |  Wires: ${project.wires.size}  |  Nodes: ${compiled.nodeCount}",
                margin + 4f,
                y,
                bodyPaint
            )
            y += 13f
            if (result != null) {
                canvas?.drawText(
                    "Simulation: ${result.mode.displayName}  |  Converged: ${result.converged}  |  Iterations: ${result.iterationsUsed}  |  Time: ${result.elapsedMs}ms",
                    margin + 4f,
                    y,
                    bodyPaint
                )
                y += 12f
                canvas?.drawText(
                    "Total Input: ${DomainSimulators.formatEng(result.totalInputPowerW, "W")}  |  Load Power: ${DomainSimulators.formatEng(result.totalDissipatedPowerW, "W")}  |  Efficiency: ${String.format(Locale.US, "%.1f%%", result.efficiencyPercent)}",
                    margin + 4f,
                    y,
                    bodyPaint
                )
                y += 16f
            } else {
                canvas?.drawText("Simulation: Schematic only (run simulation to include solved node & branch values).", margin + 4f, y, subPaint)
                y += 16f
            }

            // Section 2: Complete Bill of Materials & Full Component Parameters
            ensureSpace(26f)
            canvas?.drawText("2. Complete Bill of Materials & Electrical Parameters (${project.components.size} parts)", margin, y, h2Paint)
            y += 14f
            project.components.forEachIndexed { idx, comp ->
                val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
                val allParams = buildList {
                    spec?.parameters?.forEach { p ->
                        if (p.options.isEmpty()) {
                            val v = comp.getParam(p.key, p.defaultValue)
                            val fmt = if (p.unit.isNotEmpty()) DomainSimulators.formatEng(v, p.unit) else String.format(Locale.US, "%.4g", v)
                            add("${p.label}=$fmt")
                        } else {
                            add("${p.label}=${comp.getStringParam(p.key, p.defaultOption)}")
                        }
                    }
                    if (spec == null) {
                        comp.numericParams.forEach { (k, v) -> add("$k=$v") }
                    }
                }.joinToString(", ")

                val customPart = if (comp.customLabel.isNotBlank() && comp.customLabel != comp.refDes) " \"${comp.customLabel}\"" else ""
                val rotPart = if (comp.rotationDeg != 0f) " [${comp.rotationDeg.toInt()}°]" else ""
                val line = "${idx + 1}. ${comp.refDes}$customPart — ${spec?.name ?: comp.typeId}$rotPart"
                drawWrappedText(line, margin + 4f, 98, bodyPaint, 11f)
                if (allParams.isNotEmpty()) {
                    drawWrappedText("Params: $allParams", margin + 16f, 94, subPaint, 10.5f)
                }
            }
            y += 8f

            // Section 3: Node Voltages & Netlist Connectivity
            ensureSpace(26f)
            val nodeVoltages = result?.timeSeries?.lastOrNull()?.nodeVoltages ?: result?.nodeVoltages ?: emptyMap()
            canvas?.drawText("3. Circuit Nodes & Solved Voltages (${compiled.nodeCount} non-ground nodes)", margin, y, h2Paint)
            y += 14f
            val nodeToPins = mutableMapOf<Int, MutableList<String>>()
            val refById = project.components.associateBy { it.instanceId }
            compiled.pinToNode.forEach { (pair, nodeId) ->
                val ref = refById[pair.first]?.refDes ?: pair.first
                nodeToPins.getOrPut(nodeId) { mutableListOf() }.add("$ref.${pair.second}")
            }
            (0..compiled.nodeCount).forEach { nodeId ->
                val pinsStr = nodeToPins[nodeId]?.sorted()?.joinToString(", ") ?: ""
                if (pinsStr.isNotEmpty()) {
                    val vStr = if (nodeId == 0) "0.000 V (GND)" else nodeVoltages[nodeId]?.let { String.format(Locale.US, "%.4f V", it) } ?: "Unsolved"
                    drawWrappedText("Node $nodeId [$vStr]: $pinsStr", margin + 4f, 96, bodyPaint, 11f)
                }
            }
            y += 8f

            // Section 4: Branch Telemetry & Power Analysis
            if (result != null && result.telemetry.isNotEmpty()) {
                ensureSpace(26f)
                canvas?.drawText("4. Component Branch Voltages, Currents & Power (${result.telemetry.size} entries)", margin, y, h2Paint)
                y += 14f
                result.telemetry.values.forEach { t ->
                    val extra = buildList {
                        t.logicHigh?.let { add(if (it) "LOGIC=HIGH(1)" else "LOGIC=LOW(0)") }
                        if (t.motorRpm > 0.5) add("RPM=${t.motorRpm.toInt()}")
                        t.faultMessage?.let { add("FAULT: $it") }
                    }.joinToString(" | ")
                    val suffix = if (extra.isNotEmpty()) "  [$extra]" else ""
                    val row = "${t.refDes.padEnd(10)} ΔV=${String.format(Locale.US, "%.3f", t.voltageDropV).padStart(9)} V  |  I=${DomainSimulators.formatEng(t.currentA, "A").padStart(9)}  |  P=${DomainSimulators.formatEng(t.powerWatts, "W")}$suffix"
                    drawWrappedText(row, margin + 4f, 98, bodyPaint, 11f)
                }
                y += 8f
            }

            // Section 5: Annotations & DRC / Fault Diagnostics
            if (project.annotations.isNotEmpty()) {
                ensureSpace(24f)
                canvas?.drawText("5. Schematic Annotations (${project.annotations.size})", margin, y, h2Paint)
                y += 13f
                project.annotations.forEach { ann ->
                    drawWrappedText("• (${ann.x}, ${ann.y}) ${ann.text}", margin + 4f, 98, subPaint, 11f)
                }
                y += 6f
            }

            val allDrc = (result?.drcIssues ?: compiled.drcIssues)
            if (allDrc.isNotEmpty()) {
                ensureSpace(24f)
                canvas?.drawText("6. DRC & Troubleshooting Diagnostics (${allDrc.size})", margin, y, h2Paint)
                y += 13f
                allDrc.forEach { d ->
                    drawWrappedText("[${d.severity}] ${d.title}: ${d.description} -> ${d.resolution}", margin + 4f, 98, subPaint, 11f)
                }
            }

            currentPage?.let { doc.finishPage(it) }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    fun exportPdfReport(
        context: Context,
        project: CircuitProject,
        result: SimulationResult?,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ): File {
        val file = confinedExportFile(context, "${safeProjectName(project)}_report.pdf")
        FileOutputStream(file).use { out ->
            writePdfReportToStream(out, project, result, style)
        }
        return file
    }

    fun savePngToDevice(
        context: Context,
        project: CircuitProject,
        result: SimulationResult?,
        sheetId: String = "main",
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ): SavedExportResult {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeProjectName(project)}_$ts.png"
        val cacheFile = exportSchematicPng(context, project, result, sheetId, style)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PerfectSimulator")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    cacheFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return SavedExportResult(fileName, "Pictures/PerfectSimulator/$fileName", uri, cacheFile)
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_PICTURES), "PerfectSimulator").apply { mkdirs() }
        val dest = File(fallbackDir, fileName)
        cacheFile.copyTo(dest, overwrite = true)
        return SavedExportResult(fileName, dest.absolutePath, Uri.fromFile(dest), cacheFile)
    }

    fun savePdfToDevice(
        context: Context,
        project: CircuitProject,
        result: SimulationResult?,
        style: DiagramExportStyle = DiagramExportStyle.PRINT_LIGHT
    ): SavedExportResult {
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "${safeProjectName(project)}_$ts.pdf"
        val cacheFile = exportPdfReport(context, project, result, style)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/PerfectSimulator")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    cacheFile.inputStream().use { input -> input.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                return SavedExportResult(fileName, "Downloads/PerfectSimulator/$fileName", uri, cacheFile)
            }
        }

        val fallbackDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS), "PerfectSimulator").apply { mkdirs() }
        val dest = File(fallbackDir, fileName)
        cacheFile.copyTo(dest, overwrite = true)
        return SavedExportResult(fileName, dest.absolutePath, Uri.fromFile(dest), cacheFile)
    }

    private fun drawPngDetailsFooter(
        canvas: Canvas,
        project: CircuitProject,
        sheetId: String,
        result: SimulationResult?,
        pal: ExportPalette,
        width: Float,
        topY: Float,
        bottomY: Float
    ) {
        val pad = 24f
        val colW = (width - pad * 4f) / 3f
        val panelFill = Paint().apply { color = pal.panelBg; style = Paint.Style.FILL }
        val panelStroke = Paint().apply { color = pal.border; style = Paint.Style.STROKE; strokeWidth = 2f }
        val hdrPaint = Paint().apply {
            color = pal.accent
            textSize = 22f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val rowPaint = Paint().apply {
            color = pal.labelText
            textSize = 17f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }
        val mutedPaint = Paint().apply {
            color = pal.mutedText
            textSize = 16f
            typeface = Typeface.MONOSPACE
            isAntiAlias = true
        }

        val boxes = listOf(
            RectF(pad, topY, pad + colW, bottomY),
            RectF(pad * 2 + colW, topY, pad * 2 + colW * 2, bottomY),
            RectF(pad * 3 + colW * 2, topY, pad * 3 + colW * 3, bottomY)
        )
        boxes.forEach { r ->
            canvas.drawRect(r, panelFill)
            canvas.drawRect(r, panelStroke)
        }

        val lineH = 22f
        val maxRows = ((bottomY - topY - 48f) / lineH).toInt().coerceAtLeast(1)

        // Box 1: Component Schedule (BOM)
        val sheetComps = project.components.filter { it.sheetId == sheetId }
        canvas.drawText("BILL OF MATERIALS (${sheetComps.size} PARTS)", boxes[0].left + 14f, topY + 28f, hdrPaint)
        var y1 = topY + 54f
        sheetComps.take(maxRows).forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            val pSummary = if (spec != null) DiagramExportRenderer.formatPrimaryParamsSummary(comp, spec, 3) else ""
            val txt = "${comp.refDes}: ${spec?.name?.take(22) ?: comp.typeId} [$pSummary]".take(64)
            canvas.drawText(txt, boxes[0].left + 14f, y1, rowPaint)
            y1 += lineH
        }
        if (sheetComps.size > maxRows) {
            canvas.drawText("+ ${sheetComps.size - maxRows} more parts (see PDF for full BOM)", boxes[0].left + 14f, bottomY - 12f, mutedPaint)
        }

        // Box 2: Node Voltages & Netlist
        val netlist = result?.netlist ?: ConnectivityEngine.compile(project, sheetId)
        val nodeVoltages = result?.timeSeries?.lastOrNull()?.nodeVoltages ?: result?.nodeVoltages ?: emptyMap()
        val refById = project.components.associateBy { it.instanceId }
        val nodePins = mutableMapOf<Int, MutableList<String>>()
        netlist.pinToNode.forEach { (pair, nid) ->
            val ref = refById[pair.first]?.refDes ?: pair.first
            nodePins.getOrPut(nid) { mutableListOf() }.add("$ref.${pair.second}")
        }
        canvas.drawText("NODE VOLTAGES & NETLIST (${netlist.nodeCount} NODES)", boxes[1].left + 14f, topY + 28f, hdrPaint)
        var y2 = topY + 54f
        var shownNodes = 0
        for (nid in 1..netlist.nodeCount) {
            if (shownNodes >= maxRows) break
            val vStr = nodeVoltages[nid]?.let { String.format(Locale.US, "%7.2fV", it) } ?: "  --    "
            val pins = nodePins[nid]?.take(4)?.joinToString(",") ?: ""
            canvas.drawText("N${nid.toString().padEnd(2)} $vStr | $pins".take(64), boxes[1].left + 14f, y2, rowPaint)
            y2 += lineH
            shownNodes++
        }
        if (netlist.nodeCount == 0) {
            canvas.drawText("Connect wires & ground to compile nodes.", boxes[1].left + 14f, y2, mutedPaint)
        } else if (netlist.nodeCount > maxRows) {
            canvas.drawText("+ ${netlist.nodeCount - maxRows} more nodes (see PDF report)", boxes[1].left + 14f, bottomY - 12f, mutedPaint)
        }

        // Box 3: Simulation Telemetry & Power Summary
        canvas.drawText("TELEMETRY & POWER ANALYSIS", boxes[2].left + 14f, topY + 28f, hdrPaint)
        var y3 = topY + 54f
        if (result == null) {
            canvas.drawText("Run simulation to attach live V / I / P", boxes[2].left + 14f, y3, mutedPaint)
            y3 += lineH
            canvas.drawText("measurements to every branch & node.", boxes[2].left + 14f, y3, mutedPaint)
        } else {
            val statusStr = "Mode: ${result.mode.shortName} | Pin=${DomainSimulators.formatEng(result.totalInputPowerW, "W")} | Eff=${String.format(Locale.US, "%.1f%%", result.efficiencyPercent)}"
            canvas.drawText(statusStr.take(64), boxes[2].left + 14f, y3, mutedPaint)
            y3 += lineH
            result.telemetry.values.take((maxRows - 1).coerceAtLeast(1)).forEach { t ->
                val line = "${t.refDes.padEnd(7)} ${String.format(Locale.US, "%.2fV", t.voltageDropV)} | ${DomainSimulators.formatEng(t.currentA, "A")} | ${DomainSimulators.formatEng(t.powerWatts, "W")}"
                canvas.drawText(line.take(64), boxes[2].left + 14f, y3, rowPaint)
                y3 += lineH
            }
        }
    }
}

