package com.example.data.storage

import android.content.Context
import com.example.domain.calculators.BoqCategory
import com.example.domain.calculators.BoqLineItem
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class SavedProposalRecord(
    val id: String = UUID.randomUUID().toString(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val clientName: String,
    val siteLocation: String,
    val systemKw: Double,
    val panelWatts: Double = 580.0,
    val panelModel: String = "N-Type TOPCon Bifacial",
    val inverterModel: String = "Grid-Tied String Inverter",
    val batteryKwh: Double = 0.0,
    val batteryModel: String = "48V 100Ah LFP Module",
    val includeNetMeter: Boolean = true,
    val currencyCode: String = "BDT",
    val grandTotal: Double,
    val psh: Double = 4.7,
    val shadeLossPct: Double = 2.0,
    val discountPct: Double = 0.0,
    val marginPct: Double = 8.0,
    val vatPct: Double = 5.0,
    val tariffPerKwh: Double = 10.5,
    val items: List<BoqLineItem> = emptyList()
)

enum class AuditCheckStatus(val label: String) {
    PASS("Pass"),
    ATTENTION("Attn"),
    FAIL("Fail"),
    NA("N/A")
}

data class AuditCheckItem(
    val id: String,
    val section: String,
    val title: String,
    val status: AuditCheckStatus = AuditCheckStatus.PASS,
    val note: String = "",
    val weight: Int = 2,
    val critical: Boolean = false
)

enum class AuditVerdict(val label: String) {
    PASS("PASS"),
    CONDITIONAL("CONDITIONAL PASS"),
    FAIL("FAIL - HOLD")
}

data class SiteAuditScoreSummary(
    val checklistScorePct: Int,
    val overallScorePct: Int,
    val earnedPoints: Double,
    val maxPoints: Double,
    val passCount: Int,
    val attnCount: Int,
    val failCount: Int,
    val naCount: Int,
    val criticalFailCount: Int,
    val flaggedStringCount: Int,
    val electricalChecksPassed: Int,
    val electricalChecksTotal: Int,
    val electricalFailures: List<String>,
    val verdict: AuditVerdict
)

data class StringTestRow(
    val id: String = UUID.randomUUID().toString(),
    val label: String,
    val vocV: Double,
    val vmpV: Double,
    val iscA: Double,
    val impA: Double,
    val insulationMOhm: Double,
    val polarityOk: Boolean = true
)

data class SavedSiteAuditRecord(
    val id: String = UUID.randomUUID().toString(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val clientName: String,
    val siteAddress: String,
    val roofType: String = "RCC Concrete",
    val utilityName: String = "DPDC",
    val meterLoadKw: Double = 15.0,
    val roofAreaSqm: Double = 110.0,
    val tiltDeg: Double = 20.0,
    val azimuthDeg: Double = 180.0,
    val inspectorName: String = "",
    val inverterSn: String = "",
    val netMeterSn: String = "",
    val earthPitOhm: Double = 1.8,
    val insulationMOhm: Double = 120.0,
    val acLN: Double = 231.0,
    val acLE: Double = 230.0,
    val acNE: Double = 0.8,
    val rcdTripMs: Double = 24.0,
    val notes: String = "",
    val checklist: List<AuditCheckItem> = emptyList(),
    val strings: List<StringTestRow> = emptyList()
)

object LocalReportHistoryStore {

    private const val HISTORY_DIR = "history"
    private const val PROPOSALS_FILE = "boq_proposals.json"
    private const val AUDITS_FILE = "site_audits.json"
    private const val MAX_RECORDS = 50

    private fun historyDir(context: Context): File =
        File(context.filesDir, HISTORY_DIR).apply { mkdirs() }

    private fun writeAtomic(dir: File, fileName: String, content: String) {
        val tmp = File(dir, "$fileName.tmp")
        tmp.writeText(content, Charsets.UTF_8)
        val target = File(dir, fileName)
        if (!tmp.renameTo(target)) {
            target.writeText(content, Charsets.UTF_8)
            tmp.delete()
        }
    }

    // ---- BOQ PROPOSALS ----

    fun listProposals(context: Context): List<SavedProposalRecord> {
        val file = File(historyDir(context), PROPOSALS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching { proposalsFromJson(file.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    fun saveProposal(context: Context, record: SavedProposalRecord): List<SavedProposalRecord> {
        val current = listProposals(context).filterNot { it.id == record.id }
        val updated = (listOf(record) + current).take(MAX_RECORDS)
        writeAtomic(historyDir(context), PROPOSALS_FILE, proposalsToJson(updated))
        return updated
    }

    fun deleteProposal(context: Context, id: String): List<SavedProposalRecord> {
        val updated = listProposals(context).filterNot { it.id == id }
        writeAtomic(historyDir(context), PROPOSALS_FILE, proposalsToJson(updated))
        return updated
    }

    fun proposalsToJson(list: List<SavedProposalRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val itemsArr = JSONArray()
            r.items.forEach { item ->
                itemsArr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("title", item.title)
                        put("spec", item.spec)
                        put("category", item.category.name)
                        put("unit", item.unit)
                        put("quantity", item.quantity)
                        put("unitPrice", item.unitPrice)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("createdAtMs", r.createdAtMs)
                    put("clientName", r.clientName)
                    put("siteLocation", r.siteLocation)
                    put("systemKw", r.systemKw)
                    put("panelWatts", r.panelWatts)
                    put("panelModel", r.panelModel)
                    put("inverterModel", r.inverterModel)
                    put("batteryKwh", r.batteryKwh)
                    put("batteryModel", r.batteryModel)
                    put("includeNetMeter", r.includeNetMeter)
                    put("currencyCode", r.currencyCode)
                    put("grandTotal", r.grandTotal)
                    put("psh", r.psh)
                    put("shadeLossPct", r.shadeLossPct)
                    put("discountPct", r.discountPct)
                    put("marginPct", r.marginPct)
                    put("vatPct", r.vatPct)
                    put("tariffPerKwh", r.tariffPerKwh)
                    put("items", itemsArr)
                }
            )
        }
        return JSONObject().put("version", 1).put("records", arr).toString(2)
    }

    fun proposalsFromJson(raw: String): List<SavedProposalRecord> {
        val arr = JSONObject(raw).optJSONArray("records") ?: return emptyList()
        val out = mutableListOf<SavedProposalRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val itemsArr = o.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<BoqLineItem>()
            for (j in 0 until itemsArr.length()) {
                val io = itemsArr.optJSONObject(j) ?: continue
                val catName = io.optString("category", BoqCategory.BOS.name)
                val cat = runCatching { BoqCategory.valueOf(catName) }.getOrDefault(BoqCategory.BOS)
                items.add(
                    BoqLineItem(
                        id = io.optString("id", "item_${i}_$j"),
                        title = io.optString("title", "Item"),
                        spec = io.optString("spec", ""),
                        category = cat,
                        unit = io.optString("unit", "lot"),
                        quantity = io.optDouble("quantity", 1.0),
                        unitPrice = io.optDouble("unitPrice", 0.0)
                    )
                )
            }
            out.add(
                SavedProposalRecord(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    createdAtMs = o.optLong("createdAtMs", 0L),
                    clientName = o.optString("clientName", "Client"),
                    siteLocation = o.optString("siteLocation", ""),
                    systemKw = o.optDouble("systemKw", 10.0),
                    panelWatts = o.optDouble("panelWatts", 580.0),
                    panelModel = o.optString("panelModel", "N-Type TOPCon Bifacial"),
                    inverterModel = o.optString("inverterModel", "Grid-Tied String Inverter"),
                    batteryKwh = o.optDouble("batteryKwh", 0.0),
                    batteryModel = o.optString("batteryModel", "48V 100Ah LFP Module"),
                    includeNetMeter = o.optBoolean("includeNetMeter", true),
                    currencyCode = o.optString("currencyCode", "BDT"),
                    grandTotal = o.optDouble("grandTotal", 0.0),
                    psh = o.optDouble("psh", 4.7),
                    shadeLossPct = o.optDouble("shadeLossPct", 2.0),
                    discountPct = o.optDouble("discountPct", 0.0),
                    marginPct = o.optDouble("marginPct", 8.0),
                    vatPct = o.optDouble("vatPct", 5.0),
                    tariffPerKwh = o.optDouble("tariffPerKwh", 10.5),
                    items = items
                )
            )
        }
        return out
    }

    // ---- SITE AUDITS & COMMISSIONING ----

    fun listAudits(context: Context): List<SavedSiteAuditRecord> {
        val file = File(historyDir(context), AUDITS_FILE)
        if (!file.exists()) return emptyList()
        return runCatching { auditsFromJson(file.readText(Charsets.UTF_8)) }
            .getOrDefault(emptyList())
    }

    fun saveAudit(context: Context, record: SavedSiteAuditRecord): List<SavedSiteAuditRecord> {
        val current = listAudits(context).filterNot { it.id == record.id }
        val updated = (listOf(record) + current).take(MAX_RECORDS)
        writeAtomic(historyDir(context), AUDITS_FILE, auditsToJson(updated))
        return updated
    }

    fun deleteAudit(context: Context, id: String): List<SavedSiteAuditRecord> {
        val updated = listAudits(context).filterNot { it.id == id }
        writeAtomic(historyDir(context), AUDITS_FILE, auditsToJson(updated))
        return updated
    }

    fun auditsToJson(list: List<SavedSiteAuditRecord>): String {
        val arr = JSONArray()
        list.forEach { r ->
            val checks = JSONArray()
            r.checklist.forEach { c ->
                checks.put(
                    JSONObject().apply {
                        put("id", c.id)
                        put("section", c.section)
                        put("title", c.title)
                        put("status", c.status.name)
                        put("note", c.note)
                        put("weight", c.weight)
                        put("critical", c.critical)
                    }
                )
            }
            val strs = JSONArray()
            r.strings.forEach { s ->
                strs.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("label", s.label)
                        put("vocV", s.vocV)
                        put("vmpV", s.vmpV)
                        put("iscA", s.iscA)
                        put("impA", s.impA)
                        put("insulationMOhm", s.insulationMOhm)
                        put("polarityOk", s.polarityOk)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("createdAtMs", r.createdAtMs)
                    put("clientName", r.clientName)
                    put("siteAddress", r.siteAddress)
                    put("roofType", r.roofType)
                    put("utilityName", r.utilityName)
                    put("meterLoadKw", r.meterLoadKw)
                    put("roofAreaSqm", r.roofAreaSqm)
                    put("tiltDeg", r.tiltDeg)
                    put("azimuthDeg", r.azimuthDeg)
                    put("inspectorName", r.inspectorName)
                    put("inverterSn", r.inverterSn)
                    put("netMeterSn", r.netMeterSn)
                    put("earthPitOhm", r.earthPitOhm)
                    put("insulationMOhm", r.insulationMOhm)
                    put("acLN", r.acLN)
                    put("acLE", r.acLE)
                    put("acNE", r.acNE)
                    put("rcdTripMs", r.rcdTripMs)
                    put("notes", r.notes)
                    put("checklist", checks)
                    put("strings", strs)
                }
            )
        }
        return JSONObject().put("version", 1).put("records", arr).toString(2)
    }

    fun auditsFromJson(raw: String): List<SavedSiteAuditRecord> {
        val arr = JSONObject(raw).optJSONArray("records") ?: return emptyList()
        val out = mutableListOf<SavedSiteAuditRecord>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val checksArr = o.optJSONArray("checklist") ?: JSONArray()
            val checks = mutableListOf<AuditCheckItem>()
            for (j in 0 until checksArr.length()) {
                val co = checksArr.optJSONObject(j) ?: continue
                val st = runCatching {
                    AuditCheckStatus.valueOf(co.optString("status", AuditCheckStatus.PASS.name))
                }.getOrDefault(AuditCheckStatus.PASS)
                checks.add(
                    AuditCheckItem(
                        id = co.optString("id", "c_${i}_$j"),
                        section = co.optString("section", "General"),
                        title = co.optString("title", ""),
                        status = st,
                        note = co.optString("note", ""),
                        weight = co.optInt("weight", 2).coerceIn(1, 3),
                        critical = co.optBoolean("critical", false)
                    )
                )
            }
            val strArr = o.optJSONArray("strings") ?: JSONArray()
            val strs = mutableListOf<StringTestRow>()
            for (j in 0 until strArr.length()) {
                val so = strArr.optJSONObject(j) ?: continue
                strs.add(
                    StringTestRow(
                        id = so.optString("id", "s_${i}_$j"),
                        label = so.optString("label", "STR-${j + 1}"),
                        vocV = so.optDouble("vocV", 0.0),
                        vmpV = so.optDouble("vmpV", 0.0),
                        iscA = so.optDouble("iscA", 0.0),
                        impA = so.optDouble("impA", 0.0),
                        insulationMOhm = so.optDouble("insulationMOhm", 100.0),
                        polarityOk = so.optBoolean("polarityOk", true)
                    )
                )
            }
            out.add(
                SavedSiteAuditRecord(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    createdAtMs = o.optLong("createdAtMs", 0L),
                    clientName = o.optString("clientName", "Site"),
                    siteAddress = o.optString("siteAddress", ""),
                    roofType = o.optString("roofType", "RCC Concrete"),
                    utilityName = o.optString("utilityName", "DPDC"),
                    meterLoadKw = o.optDouble("meterLoadKw", 15.0),
                    roofAreaSqm = o.optDouble("roofAreaSqm", 110.0),
                    tiltDeg = o.optDouble("tiltDeg", 20.0),
                    azimuthDeg = o.optDouble("azimuthDeg", 180.0),
                    inspectorName = o.optString("inspectorName", ""),
                    inverterSn = o.optString("inverterSn", ""),
                    netMeterSn = o.optString("netMeterSn", ""),
                    earthPitOhm = o.optDouble("earthPitOhm", 1.8),
                    insulationMOhm = o.optDouble("insulationMOhm", 120.0),
                    acLN = o.optDouble("acLN", 231.0),
                    acLE = o.optDouble("acLE", 230.0),
                    acNE = o.optDouble("acNE", 0.8),
                    rcdTripMs = o.optDouble("rcdTripMs", 24.0),
                    notes = o.optString("notes", ""),
                    checklist = checks,
                    strings = strs
                )
            )
        }
        return out
    }

    fun evaluateAuditScore(record: SavedSiteAuditRecord): SiteAuditScoreSummary {
        var maxPts = 0.0
        var earnedPts = 0.0
        var passCnt = 0
        var attnCnt = 0
        var failCnt = 0
        var naCnt = 0
        var critFailCnt = 0

        record.checklist.forEach { item ->
            val w = item.weight.coerceIn(1, 3).toDouble()
            when (item.status) {
                AuditCheckStatus.PASS -> {
                    passCnt++
                    maxPts += w
                    earnedPts += w
                }
                AuditCheckStatus.ATTENTION -> {
                    attnCnt++
                    maxPts += w
                    earnedPts += w * 0.5
                }
                AuditCheckStatus.FAIL -> {
                    failCnt++
                    maxPts += w
                    if (item.critical) critFailCnt++
                }
                AuditCheckStatus.NA -> {
                    naCnt++
                }
            }
        }

        val checklistPct = if (maxPts > 0.0) ((earnedPts / maxPts) * 100.0).toInt().coerceIn(0, 100) else 100

        val avgVoc = record.strings.map { it.vocV }.takeIf { it.isNotEmpty() }?.average() ?: 0.0
        val flaggedStrings = record.strings.count { s ->
            val spread = if (avgVoc > 1.0) kotlin.math.abs(s.vocV - avgVoc) / avgVoc * 100.0 else 0.0
            !s.polarityOk || s.insulationMOhm < 1.0 || spread > 5.0
        }

        val failures = buildList {
            if (record.earthPitOhm > 5.0) add("Earth pit ${String.format(java.util.Locale.US, "%.1f", record.earthPitOhm)} Ω > 5 Ω")
            if (record.insulationMOhm < 1.0) add("AC IR ${String.format(java.util.Locale.US, "%.1f", record.insulationMOhm)} MΩ < 1 MΩ")
            if (record.rcdTripMs > 300.0) add("RCD trip ${String.format(java.util.Locale.US, "%.0f", record.rcdTripMs)} ms > 300 ms")
            if (flaggedStrings > 0) add("$flaggedStrings PV string(s) flagged")
        }
        val elecTotal = 4
        val elecPassed = (elecTotal - failures.size).coerceIn(0, elecTotal)
        val elecPct = ((elecPassed.toDouble() / elecTotal) * 100.0).toInt()

        val overallPct = if (maxPts > 0.0) {
            (checklistPct * 0.75 + elecPct * 0.25).toInt().coerceIn(0, 100)
        } else {
            elecPct
        }

        val verdict = when {
            critFailCnt > 0 || failures.isNotEmpty() || overallPct < 60 -> AuditVerdict.FAIL
            failCnt > 0 || attnCnt > 0 || overallPct < 85 -> AuditVerdict.CONDITIONAL
            else -> AuditVerdict.PASS
        }

        return SiteAuditScoreSummary(
            checklistScorePct = checklistPct,
            overallScorePct = overallPct,
            earnedPoints = earnedPts,
            maxPoints = maxPts,
            passCount = passCnt,
            attnCount = attnCnt,
            failCount = failCnt,
            naCount = naCnt,
            criticalFailCount = critFailCnt,
            flaggedStringCount = flaggedStrings,
            electricalChecksPassed = elecPassed,
            electricalChecksTotal = elecTotal,
            electricalFailures = failures,
            verdict = verdict
        )
    }
}
