package com.example.domain.reference

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class SredaRegistryCategory(
    val label: String,
    val shortLabel: String,
    val url: String,
    val expectedPortalCount: Int,
    val unit: String
) {
    MODULE(
        label = "Approved Solar Modules",
        shortLabel = "Modules",
        url = SredaApprovedModels.URL_APPROVED_MODULES,
        expectedPortalCount = 237,
        unit = "Wp"
    ),
    INVERTER_3PH(
        label = "Approved 3Φ Inverters",
        shortLabel = "3Φ Inverters",
        url = SredaApprovedModels.URL_APPROVED_3PH_INVERTERS,
        expectedPortalCount = 269,
        unit = "kW"
    ),
    INVERTER_1PH(
        label = "Approved 1Φ Inverters",
        shortLabel = "1Φ Inverters",
        url = SredaApprovedModels.URL_APPROVED_1PH_INVERTERS,
        expectedPortalCount = 46,
        unit = "kW"
    )
}

data class SredaOfficialRecord(
    val id: String,
    val sl: String,
    val category: SredaRegistryCategory,
    val brand: String,
    val model: String,
    val capacity: String,
    val standards: String,
    val labReference: String
)

data class SredaRegistrySnapshot(
    val records: List<SredaOfficialRecord> = emptyList(),
    val lastSyncedEpochMs: Long = 0L,
    val statusNote: String = "Not synced yet"
) {
    fun countFor(category: SredaRegistryCategory): Int = records.count { it.category == category }
}

data class SredaCategorySyncResult(
    val category: SredaRegistryCategory,
    val fetchedCount: Int,
    val errorMessage: String? = null
)

data class SredaSyncAllResult(
    val snapshot: SredaRegistrySnapshot,
    val perCategory: List<SredaCategorySyncResult>
)

object SredaLiveRegistrySync {

    private const val CACHE_FILE_NAME = "sreda_official_registry.json"
    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 18_000

    private val trRegex = Regex("<tr[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val tdRegex = Regex("<t[dh][^>]*>(.*?)</t[dh]>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val tagRegex = Regex("<[^>]+>")
    private val wsRegex = Regex("\\s+")
    private val numericEntityRegex = Regex("&#(\\d+);")

    fun loadCache(context: Context): SredaRegistrySnapshot {
        val file = File(context.filesDir, CACHE_FILE_NAME)
        if (!file.exists()) return SredaRegistrySnapshot()
        return runCatching {
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val lastSynced = root.optLong("lastSyncedEpochMs", 0L)
            val statusNote = root.optString("statusNote", "Cached")
            val arr = root.optJSONArray("records") ?: JSONArray()
            val list = buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val cat = SredaRegistryCategory.entries.firstOrNull {
                        it.name == obj.optString("category")
                    } ?: continue
                    val brand = obj.optString("brand").trim()
                    val model = obj.optString("model").trim()
                    if (brand.isEmpty() && model.isEmpty()) continue
                    add(
                        SredaOfficialRecord(
                            id = obj.optString("id").ifBlank { "${cat.name}_${i}_${model.hashCode()}" },
                            sl = obj.optString("sl"),
                            category = cat,
                            brand = brand,
                            model = model,
                            capacity = obj.optString("capacity"),
                            standards = obj.optString("standards"),
                            labReference = obj.optString("labReference")
                        )
                    )
                }
            }
            SredaRegistrySnapshot(
                records = list,
                lastSyncedEpochMs = lastSynced,
                statusNote = statusNote
            )
        }.getOrDefault(SredaRegistrySnapshot())
    }

    fun saveCache(context: Context, snapshot: SredaRegistrySnapshot) {
        runCatching {
            val arr = JSONArray()
            snapshot.records.forEach { rec ->
                arr.put(
                    JSONObject().apply {
                        put("id", rec.id)
                        put("sl", rec.sl)
                        put("category", rec.category.name)
                        put("brand", rec.brand)
                        put("model", rec.model)
                        put("capacity", rec.capacity)
                        put("standards", rec.standards)
                        put("labReference", rec.labReference)
                    }
                )
            }
            val root = JSONObject().apply {
                put("lastSyncedEpochMs", snapshot.lastSyncedEpochMs)
                put("statusNote", snapshot.statusNote)
                put("records", arr)
            }
            File(context.filesDir, CACHE_FILE_NAME).writeText(root.toString(), Charsets.UTF_8)
        }
    }

    suspend fun syncAllFromSreda(
        context: Context,
        existingSnapshot: SredaRegistrySnapshot = loadCache(context)
    ): SredaSyncAllResult = withContext(Dispatchers.IO) {
        val mergedByCategory = existingSnapshot.records.groupBy { it.category }.toMutableMap()
        val outcomes = mutableListOf<SredaCategorySyncResult>()

        SredaRegistryCategory.entries.forEach { category ->
            val result = runCatching {
                val html = fetchUrlText(category.url)
                parseHtmlTable(html, category)
            }
            result.fold(
                onSuccess = { parsed ->
                    if (parsed.isNotEmpty()) {
                        mergedByCategory[category] = parsed
                        outcomes += SredaCategorySyncResult(category, parsed.size, null)
                    } else {
                        outcomes += SredaCategorySyncResult(
                            category,
                            0,
                            "No table rows detected (portal may require browser/JS or CSV import)."
                        )
                    }
                },
                onFailure = { err ->
                    outcomes += SredaCategorySyncResult(
                        category,
                        0,
                        err.message ?: "Network error"
                    )
                }
            )
        }

        val allRecords = SredaRegistryCategory.entries.flatMap { mergedByCategory[it].orEmpty() }
        val totalFetched = outcomes.sumOf { it.fetchedCount }
        val failures = outcomes.count { it.errorMessage != null }
        val note = when {
            totalFetched > 0 && failures == 0 -> "Synced $totalFetched official SREDA records"
            totalFetched > 0 -> "Synced $totalFetched records ($failures list(s) kept previous/unavailable)"
            else -> "Could not parse live SREDA tables — open portal link or paste/import rows"
        }
        val nextSnapshot = SredaRegistrySnapshot(
            records = allRecords,
            lastSyncedEpochMs = if (totalFetched > 0) System.currentTimeMillis() else existingSnapshot.lastSyncedEpochMs,
            statusNote = note
        )
        if (totalFetched > 0) {
            saveCache(context, nextSnapshot)
        }
        SredaSyncAllResult(nextSnapshot, outcomes)
    }

    fun mergeImportedRecords(
        context: Context,
        category: SredaRegistryCategory,
        rawText: String,
        existingSnapshot: SredaRegistrySnapshot = loadCache(context)
    ): Pair<SredaRegistrySnapshot, Int> {
        val parsed = if (rawText.contains("<tr", ignoreCase = true) && rawText.contains("<td", ignoreCase = true)) {
            parseHtmlTable(rawText, category)
        } else {
            parseDelimitedTable(rawText, category)
        }
        if (parsed.isEmpty()) return existingSnapshot to 0

        val retained = existingSnapshot.records.filterNot { it.category == category }
        val next = SredaRegistrySnapshot(
            records = retained + parsed,
            lastSyncedEpochMs = System.currentTimeMillis(),
            statusNote = "Imported ${parsed.size} ${category.shortLabel} entries"
        )
        saveCache(context, next)
        return next to parsed.size
    }

    internal fun parseHtmlTable(html: String, category: SredaRegistryCategory): List<SredaOfficialRecord> {
        val results = mutableListOf<SredaOfficialRecord>()
        val seenKeys = mutableSetOf<String>()

        trRegex.findAll(html).forEach { rowMatch ->
            val rowHtml = rowMatch.groupValues[1]
            val cells = tdRegex.findAll(rowHtml)
                .map { cleanCellText(it.groupValues[1]) }
                .toList()
            val record = mapCellsToRecord(cells, category, results.size + 1) ?: return@forEach
            val key = "${category.name}|${record.brand.lowercase()}|${record.model.lowercase()}"
            if (seenKeys.add(key)) {
                results += record
            }
        }
        return results
    }

    internal fun parseDelimitedTable(rawText: String, category: SredaRegistryCategory): List<SredaOfficialRecord> {
        val results = mutableListOf<SredaOfficialRecord>()
        val seenKeys = mutableSetOf<String>()

        rawText.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .forEach { line ->
                val cells = when {
                    '\t' in line -> line.split('\t').map { it.trim() }
                    '|' in line -> line.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                    else -> splitCsvLine(line)
                }
                val record = mapCellsToRecord(cells, category, results.size + 1) ?: return@forEach
                val key = "${category.name}|${record.brand.lowercase()}|${record.model.lowercase()}"
                if (seenKeys.add(key)) {
                    results += record
                }
            }
        return results
    }

    private fun mapCellsToRecord(
        cells: List<String>,
        category: SredaRegistryCategory,
        fallbackIndex: Int
    ): SredaOfficialRecord? {
        if (cells.size < 3) return null
        val joinedLower = cells.joinToString(" ").lowercase()
        // Skip header rows
        if (joinedLower.contains("brand name") || joinedLower.contains("model number") || joinedLower.contains("fulfilled standard")) {
            return null
        }

        val firstIsSerial = cells[0].all { it.isDigit() || it == '.' } && cells[0].isNotBlank() && cells[0].length <= 5
        val sl = if (firstIsSerial) cells[0].trimEnd('.') else fallbackIndex.toString()
        val offset = if (firstIsSerial) 1 else 0
        if (cells.size <= offset + 1) return null

        val brand = cells.getOrNull(offset).orEmpty().trim()
        val model = cells.getOrNull(offset + 1).orEmpty().trim()
        if (brand.isEmpty() || model.isEmpty()) return null
        if (brand.equals("sl", ignoreCase = true) || brand.equals("brand", ignoreCase = true)) return null

        val capacity = cells.getOrNull(offset + 2).orEmpty().trim()
        val standards = cells.getOrNull(offset + 3).orEmpty().trim()
        val labRef = cells.drop(offset + 4).filter { it.isNotBlank() }.joinToString(" · ")

        return SredaOfficialRecord(
            id = "${category.name}_${sl}_${brand}_${model}".lowercase().replace(Regex("[^a-z0-9_]+"), "_"),
            sl = sl,
            category = category,
            brand = brand,
            model = model,
            capacity = capacity,
            standards = standards,
            labReference = labRef
        )
    }

    private fun cleanCellText(raw: String): String {
        val noTags = raw.replace(tagRegex, " ")
        val decoded = noTags
            .replace("&nbsp;", " ", ignoreCase = true)
            .replace("&amp;", "&", ignoreCase = true)
            .replace("&quot;", "\"", ignoreCase = true)
            .replace("&#39;", "'")
            .replace("&apos;", "'", ignoreCase = true)
            .replace("&lt;", "<", ignoreCase = true)
            .replace("&gt;", ">", ignoreCase = true)
            .replace(numericEntityRegex) { match ->
                match.groupValues[1].toIntOrNull()?.toChar()?.toString() ?: ""
            }
        return decoded.replace(wsRegex, " ").trim()
    }

    private fun splitCsvLine(line: String): List<String> {
        val out = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    out += sb.toString().trim()
                    sb.setLength(0)
                }
                else -> sb.append(ch)
            }
        }
        out += sb.toString().trim()
        return out
    }

    private fun fetchUrlText(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "Mozilla/5.0 (Android) PerfectSimulator/1.0")
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code from sreda.gov.bd")
            }
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
