package com.example.data.storage

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.domain.model.AppCurrency
import com.example.domain.model.CircuitProject
import com.example.domain.registry.ComponentLibraryRegistry
import com.example.simulation.DomainSimulators
import java.io.File
import java.util.Locale

data class BomItem(
    val refDesList: String,
    val quantity: Int,
    val name: String,
    val valueLabel: String,
    val typeId: String,
    val categoryName: String,
    val datasheetSummary: String,
    val unitCostUsd: Double = 0.0,
    val componentIds: List<String> = emptyList()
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
                datasheetSummary = spec?.datasheetSummary.orEmpty(),
                unitCostUsd = defaultUnitCostUsd(typeId),
                componentIds = list.sortedBy { it.refDes }.map { it.instanceId }
            )
        }.sortedWith(compareBy<BomItem> { it.categoryName }.thenBy { it.name }.thenBy { it.valueLabel })
    }

    fun currencyFromUsdRate(currency: AppCurrency): Double = when (currency) {
        AppCurrency.BDT -> 120.0
        AppCurrency.INR -> 85.0
        AppCurrency.PKR -> 278.0
        AppCurrency.USD -> 1.0
        AppCurrency.EUR -> 0.92
    }

    fun defaultUnitCostUsd(typeId: String): Double = when {
        typeId in setOf("resistor", "var_resistor", "potentiometer", "thermistor", "ldr", "mov") -> 0.25
        typeId in setOf("capacitor", "var_capacitor", "polarized_capacitor") -> 0.65
        typeId in setOf("inductor", "var_inductor") -> 1.40
        typeId in setOf("pn_diode", "zener_diode", "schottky_diode", "led", "photodiode") -> 0.35
        typeId in setOf("bjt_npn", "bjt_pnp", "mosfet_n", "mosfet_p", "jfet", "ujt", "optocoupler") -> 1.80
        typeId in setOf("opamp", "comparator", "timer_555", "voltage_regulator", "linear_regulator", "adjustable_regulator", "current_regulator") -> 2.40
        typeId in setOf("fuse", "switch_spst", "switch_spdt", "push_button") -> 3.50
        typeId in setOf("relay", "timer_relay", "thermal_overload_relay") -> 18.0
        typeId in setOf("mcb", "rcbo", "rccb", "elcb") -> 14.0
        typeId in setOf("contactor", "isolator", "fuse_switch", "spd") -> 32.0
        typeId in setOf("mccb", "motor_starter_dol", "star_delta_starter") -> 145.0
        typeId in setOf("acb", "ats_changeover", "switchgear") -> 1150.0
        typeId in setOf("vcb") -> 3200.0
        typeId in setOf("overcurrent_relay", "earth_fault_relay", "diff_relay", "uv_ov_relay", "motor_prot_relay") -> 280.0
        typeId in setOf("busbar", "bbt_trunking", "bbt_end_feed", "bbt_tee", "dist_board") -> 160.0
        typeId in setOf("bbt_tapoff") -> 95.0
        typeId in setOf("ct_sensor", "pt_sensor", "energy_meter", "bidirectional_meter") -> 45.0
        typeId in setOf("xfmr_1ph", "transformer", "autotransformer") -> 65.0
        typeId in setOf("xfmr_3ph") -> 4800.0
        typeId in setOf("motor_1ph_ind", "motor_dc", "motor_universal") -> 190.0
        typeId in setOf("motor_3ph_ind", "motor_sync", "vfd_drive", "soft_starter") -> 620.0
        typeId in setOf("diesel_generator", "gen_sync") -> 8500.0
        typeId in setOf("solar_module", "pv_array") -> 160.0
        typeId in setOf("battery", "lead_acid_battery", "li_ion_battery") -> 180.0
        typeId in setOf("battery_bank", "bess", "bess_cabinet") -> 4200.0
        typeId in setOf("bess_container") -> 48000.0
        typeId in setOf("string_inverter", "ongrid_inverter", "offgrid_inverter", "hybrid_inverter") -> 950.0
        typeId in setOf("solar_ongrid_3ph", "solar_offgrid_3ph", "solar_hybrid_3ph", "bess_pcs") -> 3400.0
        typeId in setOf("dc_combiner_box") -> 240.0
        typeId in setOf("earthing_sys", "lightning_arrester") -> 85.0
        typeId in setOf("dmm", "voltmeter_analog", "voltmeter_digital", "ammeter_dc", "ammeter_ac", "wattmeter", "pf_meter", "freq_meter", "oscilloscope_2ch", "oscilloscope_4ch") -> 35.0
        else -> 12.0
    }

    fun formatCsvWithCost(
        items: List<BomItem>,
        unitCostOverrides: Map<String, Double>,
        currency: AppCurrency
    ): String = buildString {
        val rate = currencyFromUsdRate(currency)
        appendLine("Qty,Designators,Part Name,Value / Rating,Category,Unit Cost (${currency.code}),Subtotal (${currency.code}),Notes")
        var grandTotal = 0.0
        items.forEach { item ->
            val key = "${item.typeId}_${item.valueLabel}"
            val unitCost = unitCostOverrides[key] ?: (item.unitCostUsd * rate)
            val subtotal = unitCost * item.quantity
            grandTotal += subtotal
            append(item.quantity).append(',')
            append(csvEscape(item.refDesList)).append(',')
            append(csvEscape(item.name)).append(',')
            append(csvEscape(item.valueLabel)).append(',')
            append(csvEscape(item.categoryName)).append(',')
            append(String.format(Locale.US, "%.2f", unitCost)).append(',')
            append(String.format(Locale.US, "%.2f", subtotal)).append(',')
            appendLine(csvEscape(item.datasheetSummary))
        }
        appendLine(",,,,,TOTAL (${currency.code}),${String.format(Locale.US, "%.2f", grandTotal)},")
    }

    fun formatMarkdownBom(
        projectName: String,
        items: List<BomItem>,
        unitCostOverrides: Map<String, Double>,
        currency: AppCurrency
    ): String = buildString {
        val rate = currencyFromUsdRate(currency)
        appendLine("# Bill of Materials — $projectName")
        appendLine("| Qty | Designators | Part | Value | Unit (${currency.code}) | Subtotal (${currency.code}) |")
        appendLine("|---:|---|---|---|---:|---:|")
        var total = 0.0
        items.forEach { item ->
            val key = "${item.typeId}_${item.valueLabel}"
            val unitCost = unitCostOverrides[key] ?: (item.unitCostUsd * rate)
            val sub = unitCost * item.quantity
            total += sub
            appendLine("| ${item.quantity} | ${item.refDesList} | ${item.name} | ${item.valueLabel} | ${currency.formatCompact(unitCost)} | ${currency.formatCompact(sub)} |")
        }
        appendLine("**Total Parts:** ${items.sumOf { it.quantity }} • **Estimated Total:** ${currency.formatAmount(total, if (currency == AppCurrency.USD || currency == AppCurrency.EUR) 2 else 0)}")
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
