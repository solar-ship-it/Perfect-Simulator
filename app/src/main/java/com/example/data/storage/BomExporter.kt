package com.example.data.storage

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.domain.model.CircuitProject
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.DomainSimulators
import java.io.File

data class BomItem(
    val refDesList: String,
    val quantity: Int,
    val name: String,
    val valueLabel: String,
    val typeId: String,
    val categoryName: String,
    val datasheetSummary: String
)

/**
 * Generates grouped Bill of Materials (BOM) tables from a schematic project
 * with sandboxed CSV and PDF export/share helpers.
 */
object BomExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    private fun confinedFile(context: Context, rawName: String): File {
        val dir = exportDir(context).canonicalFile
        val safeName = rawName.replace(Regex("[^A-Za-z0-9._-]"), "_").trim('_').ifBlank { "bom" }
        val target = File(dir, safeName).canonicalFile
        require(target.path.startsWith(dir.path + File.separator)) {
            "Export path escapes app export sandbox"
        }
        return target
    }

    fun generateBom(
        project: CircuitProject,
        sheetId: String? = null
    ): List<BomItem> {
        val comps = if (sheetId == null) project.components else project.components.filter { it.sheetId == sheetId }
        val nonMechanical = comps.filter { it.typeId !in setOf("ground", "earth", "neutral", "junction") }
        val grouped = nonMechanical.groupBy { comp ->
            val spec = ComponentLibraryRegistry.findByTypeId(comp.typeId)
            val valStr = primaryValueLabel(comp.typeId, comp.numericParams, comp.stringParams, spec?.parameters ?: emptyList())
            Triple(comp.typeId, valStr, spec?.name ?: comp.typeId)
        }

        return grouped.entries.map { (key, list) ->
            val (typeId, valStr, name) = key
            val spec = ComponentLibraryRegistry.findByTypeId(typeId)
            val refs = list.map { it.refDes }.sorted().joinToString(", ")
            BomItem(
                refDesList = refs,
                quantity = list.size,
                name = name,
                valueLabel = valStr,
                typeId = typeId,
                categoryName = spec?.category?.displayName ?: "General",
                datasheetSummary = spec?.datasheetSummary.orEmpty()
            )
        }.sortedWith(compareBy<BomItem> { it.categoryName }.thenBy { it.name }.thenBy { it.valueLabel })
    }

    private fun primaryValueLabel(
        typeId: String,
        numericParams: Map<String, Double>,
        stringParams: Map<String, String>,
        params: List<com.example.domain.model.ParameterDefinition>
    ): String {
        val preferredKeys = listOf("resistance", "capacitance", "inductance", "voltage", "current", "amplitude", "power", "beta", "vth", "gain")
        val targetParam = preferredKeys.firstNotNullOfOrNull { k -> params.firstOrNull { it.key == k && it.options.isEmpty() } }
            ?: params.firstOrNull { it.options.isEmpty() }
        if (targetParam != null) {
            val v = numericParams[targetParam.key] ?: targetParam.defaultValue
            val formatted = if (targetParam.unit.isNotBlank()) {
                DomainSimulators.formatEng(v, targetParam.unit)
            } else {
                String.format("%.3g", v)
            }
            val modelOpt = stringParams["model"]
            return if (!modelOpt.isNullOrBlank()) "$formatted ($modelOpt)" else formatted
        }
        val firstOpt = params.firstOrNull { it.options.isNotEmpty() }
        return firstOpt?.let { stringParams[it.key] ?: it.defaultOption } ?: "—"
    }

    fun formatCsv(items: List<BomItem>): String = buildString {
        appendLine("Qty,Designators,Part Name,Value / Rating,Category,Notes")
        items.forEach { item ->
            append(item.quantity)
            append(',')
            append(csvEscape(item.refDesList))
            append(',')
            append(csvEscape(item.name))
            append(',')
            append(csvEscape(item.valueLabel))
            append(',')
            append(csvEscape(item.categoryName))
            append(',')
            appendLine(csvEscape(item.datasheetSummary))
        }
    }

    private fun csvEscape(raw: String): String {
        val clean = raw.replace("\"", "\"\"")
        return "\"$clean\""
    }

    fun writeBomCsv(context: Context, projectName: String, items: List<BomItem>): File {
        val safeBase = projectName.replace(Regex("[^A-Za-z0-9_-]"), "_").take(36).ifBlank { "circuit" }
        val file = confinedFile(context, "bom_${safeBase}.csv")
        file.writeText(formatCsv(items), Charsets.UTF_8)
        return file
    }

    fun shareBomCsv(context: Context, projectName: String, items: List<BomItem>) {
        val file = writeBomCsv(context, projectName, items)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "BOM - $projectName")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Share Bill of Materials (CSV)").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    fun shareBomPdf(context: Context, projectName: String, items: List<BomItem>) {
        val totalParts = items.sumOf { it.quantity }
        val rows = items.map { item ->
            "${item.quantity}x ${item.refDesList}" to "${item.name} • ${item.valueLabel}"
        }
        val payload = LabReportPayload(
            id = "bom_${projectName.take(20)}",
            title = "Bill of Materials (BOM)",
            category = projectName,
            subtitle = "$totalParts total parts across ${items.size} unique line items",
            formula = "Grouped by Part Type, Value & Model Specification",
            notes = "Excludes virtual ground, earth, neutral, and junction markers.",
            keyValues = rows
        )
        LabReportExporter.shareLabPdf(context, payload)
    }
}
