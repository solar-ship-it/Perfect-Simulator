package com.example.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.domain.model.*
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.DomainSimulators
import com.example.simulation.SimulationResult
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ProjectSerialization {

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    private val projectAdapter by lazy { moshi.adapter(CircuitProject::class.java).indent("  ") }
    private val presetAdapter by lazy { moshi.adapter(CustomComponentPreset::class.java) }

    fun toJson(project: CircuitProject): String = projectAdapter.toJson(project)

    fun fromJson(jsonStr: String): CircuitProject =
        projectAdapter.fromJson(jsonStr) ?: throw IllegalArgumentException("Invalid project JSON")

    fun presetToJson(p: CustomComponentPreset): String = presetAdapter.toJson(p)

    fun presetFromJson(jsonStr: String): CustomComponentPreset =
        presetAdapter.fromJson(jsonStr) ?: throw IllegalArgumentException("Invalid preset JSON")
}

object ReportExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun exportProjectFile(context: Context, project: CircuitProject): File {
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "circuit" }
        val file = File(exportDir(context), "$safeName.psim.json")
        file.writeText(ProjectSerialization.toJson(project))
        return file
    }

    fun exportWaveformCsv(context: Context, project: CircuitProject, result: SimulationResult?): File {
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "circuit" }
        val file = File(exportDir(context), "${safeName}_waveforms.csv")
        val sb = StringBuilder()
        if (result == null || result.timeSeries.isEmpty()) {
            sb.appendLine("Component,RefDes,Voltage_V,Current_A,Power_W")
            result?.telemetry?.values?.forEach { t ->
                sb.appendLine("${t.instanceId},${t.refDes},${t.voltageDropV},${t.currentA},${t.powerWatts}")
            }
        } else {
            val nodes = (1..result.netlist.nodeCount).toList()
            val comps = project.components
            sb.append("time_s")
            nodes.forEach { n -> sb.append(",V_node$n") }
            comps.forEach { c -> sb.append(",I_${c.refDes}") }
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

    fun exportSchematicPng(context: Context, project: CircuitProject): File {
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "circuit" }
        val file = File(exportDir(context), "${safeName}_schematic.png")
        val bmp = Bitmap.createBitmap(1200, 800, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.rgb(11, 15, 23))
        drawSchematicToAndroidCanvas(canvas, project, 1200f, 800f)
        FileOutputStream(file).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
        bmp.recycle()
        return file
    }

    fun exportPdfReport(context: Context, project: CircuitProject, result: SimulationResult?): File {
        val safeName = project.name.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "circuit" }
        val file = File(exportDir(context), "${safeName}_report.pdf")
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint().apply { color = Color.rgb(15, 23, 42); textSize = 18f; isFakeBoldText = true }
        val h2Paint = Paint().apply { color = Color.rgb(2, 132, 199); textSize = 13f; isFakeBoldText = true }
        val bodyPaint = Paint().apply { color = Color.rgb(30, 41, 59); textSize = 10f }

        var y = 40f
        c.drawText("Perfect Simulator — Engineering Report", 36f, y, titlePaint)
        y += 20f
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        c.drawText("Project: ${project.name}   |   Standard: ${project.symbolStandard.label}   |   $dateStr", 36f, y, bodyPaint)
        y += 18f

        // Miniature schematic box
        c.save()
        c.translate(36f, y)
        val boxPaint = Paint().apply { color = Color.rgb(15, 23, 42); style = Paint.Style.FILL }
        c.drawRect(0f, 0f, 520f, 200f, boxPaint)
        drawSchematicToAndroidCanvas(c, project, 520f, 200f)
        c.restore()
        y += 220f

        c.drawText("1. Bill of Materials & Specifications (${project.components.size} components)", 36f, y, h2Paint)
        y += 16f
        project.components.take(14).forEach { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            val paramStr = comp.numericParams.entries.take(2).joinToString { "${it.key}=${it.value}" }
            c.drawText("• ${comp.refDes} (${spec?.name ?: comp.typeId}) [$paramStr]", 42f, y, bodyPaint)
            y += 13f
        }

        y += 10f
        c.drawText("2. Simulation Telemetry & Convergence", 36f, y, h2Paint)
        y += 16f
        if (result == null) {
            c.drawText("No simulation executed yet.", 42f, y, bodyPaint)
        } else {
            c.drawText("Mode: ${result.mode.displayName} | Converged: ${result.converged} | Iter: ${result.iterationsUsed} | Time: ${result.elapsedMs}ms", 42f, y, bodyPaint)
            y += 14f
            c.drawText("Input Power: ${DomainSimulators.formatEng(result.totalInputPowerW, "W")} | Load Power: ${DomainSimulators.formatEng(result.totalDissipatedPowerW, "W")} | Eff: ${String.format(Locale.US, "%.1f", result.efficiencyPercent)}%", 42f, y, bodyPaint)
            y += 15f
            result.telemetry.values.take(14).forEach { t ->
                if (y < 790f) {
                    c.drawText("${t.refDes}: ΔV=${String.format(Locale.US, "%.3f", t.voltageDropV)}V, I=${DomainSimulators.formatEng(t.currentA, "A")}, P=${DomainSimulators.formatEng(t.powerWatts, "W")}", 42f, y, bodyPaint)
                    y += 13f
                }
            }
            if (result.drcIssues.isNotEmpty() && y < 780f) {
                y += 8f
                c.drawText("3. DRC & Fault Warnings (${result.drcIssues.size})", 36f, y, h2Paint)
                y += 14f
                result.drcIssues.take(5).forEach { d ->
                    if (y < 820f) {
                        c.drawText("[${d.severity}] ${d.title}: ${d.resolution}", 42f, y, bodyPaint)
                        y += 13f
                    }
                }
            }
        }

        doc.finishPage(page)
        FileOutputStream(file).use { out -> doc.writeTo(out) }
        doc.close()
        return file
    }

    private fun drawSchematicToAndroidCanvas(canvas: Canvas, project: CircuitProject, w: Float, h: Float) {
        val gridPx = (minOf(w, h) / 22f).coerceIn(12f, 34f)
        val wirePaint = Paint().apply { color = Color.rgb(0, 212, 255); strokeWidth = 2.5f; isAntiAlias = true }
        val compPaint = Paint().apply { color = Color.WHITE; strokeWidth = 2.5f; style = Paint.Style.STROKE; isAntiAlias = true }
        val labelPaint = Paint().apply { color = Color.rgb(255, 159, 28); textSize = (gridPx * 0.55f).coerceIn(9f, 16f); isAntiAlias = true }

        project.wires.forEach { wire ->
            val c1 = project.components.firstOrNull { it.instanceId == wire.startComponentId } ?: return@forEach
            val c2 = project.components.firstOrNull { it.instanceId == wire.endComponentId } ?: return@forEach
            val p1 = ComponentLibraryRegistry.findByTypeId(c1.typeId)?.pins?.firstOrNull { it.id == wire.startPinId } ?: return@forEach
            val p2 = ComponentLibraryRegistry.findByTypeId(c2.typeId)?.pins?.firstOrNull { it.id == wire.endPinId } ?: return@forEach
            val pt1 = c1.getPinWorldPosition(p1)
            val pt2 = c2.getPinWorldPosition(p2)
            canvas.drawLine(pt1.x * gridPx, pt1.y * gridPx, pt2.x * gridPx, pt2.y * gridPx, wirePaint)
        }
        project.components.forEach { comp ->
            val cx = comp.x * gridPx
            val cy = comp.y * gridPx
            canvas.drawRect(cx - gridPx * 0.8f, cy - gridPx * 0.5f, cx + gridPx * 0.8f, cy + gridPx * 0.5f, compPaint)
            canvas.drawText(comp.refDes, cx - gridPx * 0.7f, cy - gridPx * 0.7f, labelPaint)
        }
    }
}
