package com.example.data.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppCurrency
import com.example.domain.model.SymbolStandard
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "simulator_settings")

data class RecentToolRecord(
    val key: String,
    val title: String
)

data class SavedLabPreset(
    val id: String,
    val labKey: String,
    val label: String,
    val summary: String,
    val data: String
)

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK_LAB,
    val symbolStandard: SymbolStandard = SymbolStandard.ANSI,
    val currency: AppCurrency = AppCurrency.BDT,
    val electronFlowMode: Boolean = false,
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val recoveryJson: String? = null,
    val favoriteToolKeys: List<String> = emptyList(),
    val recentTools: List<RecentToolRecord> = emptyList(),
    val bookmarkedDictionaryIds: Set<String> = emptySet(),
    val favoriteIcIds: Set<String> = emptySet(),
    val savedLabPresets: List<SavedLabPreset> = emptyList()
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val SYMBOL_STD = stringPreferencesKey("symbol_standard")
        val CURRENCY = stringPreferencesKey("app_currency")
        val ELECTRON_FLOW = booleanPreferencesKey("electron_flow")
        val SHOW_GRID = booleanPreferencesKey("show_grid")
        val SNAP_GRID = booleanPreferencesKey("snap_grid")
        val AUTOSAVE = booleanPreferencesKey("autosave")
        val RECOVERY_JSON = stringPreferencesKey("recovery_json")
        val FAVORITE_TOOLS = stringPreferencesKey("favorite_tool_keys")
        val RECENT_TOOLS = stringPreferencesKey("recent_tool_entries")
        val DICT_BOOKMARKS = stringPreferencesKey("dictionary_bookmarks")
        val FAVORITE_ICS = stringPreferencesKey("favorite_ic_ids")
        val SAVED_LAB_PRESETS = stringPreferencesKey("saved_lab_presets")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val favs = prefs[Keys.FAVORITE_TOOLS]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        val recents = prefs[Keys.RECENT_TOOLS]
            ?.split('\n')
            ?.mapNotNull { line ->
                val idx = line.indexOf('|')
                if (idx <= 0) null
                else RecentToolRecord(
                    key = line.substring(0, idx).trim(),
                    title = line.substring(idx + 1).trim()
                ).takeIf { it.key.isNotEmpty() && it.title.isNotEmpty() }
            }
            .orEmpty()
        UserSettings(
            themeMode = runCatching { AppThemeMode.valueOf(prefs[Keys.THEME] ?: AppThemeMode.DARK_LAB.name) }.getOrDefault(AppThemeMode.DARK_LAB),
            symbolStandard = runCatching { SymbolStandard.valueOf(prefs[Keys.SYMBOL_STD] ?: SymbolStandard.ANSI.name) }.getOrDefault(SymbolStandard.ANSI),
            currency = runCatching { AppCurrency.valueOf(prefs[Keys.CURRENCY] ?: AppCurrency.BDT.name) }.getOrDefault(AppCurrency.BDT),
            electronFlowMode = prefs[Keys.ELECTRON_FLOW] ?: false,
            showGrid = prefs[Keys.SHOW_GRID] ?: true,
            snapToGrid = prefs[Keys.SNAP_GRID] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            recoveryJson = prefs[Keys.RECOVERY_JSON],
            favoriteToolKeys = favs,
            recentTools = recents,
            bookmarkedDictionaryIds = prefs[Keys.DICT_BOOKMARKS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty(),
            favoriteIcIds = prefs[Keys.FAVORITE_ICS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toSet()
                .orEmpty(),
            savedLabPresets = prefs[Keys.SAVED_LAB_PRESETS]
                ?.split('\n')
                ?.mapNotNull { line ->
                    val cols = line.split('\t')
                    if (cols.size < 5) null
                    else SavedLabPreset(cols[0], cols[1], cols[2], cols[3], cols[4])
                }
                .orEmpty()
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME] = mode.name }
    }

    suspend fun setSymbolStandard(std: SymbolStandard) {
        context.dataStore.edit { it[Keys.SYMBOL_STD] = std.name }
    }

    suspend fun setCurrency(currency: AppCurrency) {
        context.dataStore.edit { it[Keys.CURRENCY] = currency.name }
    }

    suspend fun setElectronFlow(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ELECTRON_FLOW] = enabled }
    }

    suspend fun setShowGrid(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_GRID] = show }
    }

    suspend fun setSnapToGrid(snap: Boolean) {
        context.dataStore.edit { it[Keys.SNAP_GRID] = snap }
    }

    suspend fun setAutosave(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTOSAVE] = enabled }
    }

    suspend fun saveRecoverySnapshot(json: String?) {
        context.dataStore.edit {
            if (json == null) it.remove(Keys.RECOVERY_JSON) else it[Keys.RECOVERY_JSON] = json
        }
    }

    suspend fun toggleFavoriteTool(key: String) {
        val clean = key.trim().replace("\n", "")
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TOOLS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableList()
                ?: mutableListOf()
            if (current.contains(clean)) {
                current.remove(clean)
            } else {
                current.add(0, clean)
            }
            prefs[Keys.FAVORITE_TOOLS] = current.take(24).joinToString("\n")
        }
    }

    suspend fun recordRecentTool(key: String, title: String) {
        val cleanKey = key.trim().replace("\n", "").replace("|", "")
        val cleanTitle = title.trim().replace("\n", " ").replace("|", "/")
        if (cleanKey.isEmpty() || cleanTitle.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_TOOLS]
                ?.split('\n')
                ?.filter { it.contains('|') }
                ?.filterNot { it.substringBefore('|') == cleanKey }
                ?.toMutableList()
                ?: mutableListOf()
            current.add(0, "$cleanKey|$cleanTitle")
            prefs[Keys.RECENT_TOOLS] = current.take(10).joinToString("\n")
        }
    }

    suspend fun clearRecentTools() {
        context.dataStore.edit { it.remove(Keys.RECENT_TOOLS) }
    }

    suspend fun toggleDictionaryBookmark(termId: String) {
        val clean = termId.trim().replace("\n", "")
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.DICT_BOOKMARKS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (!current.add(clean)) {
                current.remove(clean)
            }
            prefs[Keys.DICT_BOOKMARKS] = current.joinToString("\n")
        }
    }

    suspend fun toggleFavoriteIc(icId: String) {
        val clean = icId.trim().replace("\n", "")
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_ICS]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (!current.add(clean)) {
                current.remove(clean)
            }
            prefs[Keys.FAVORITE_ICS] = current.joinToString("\n")
        }
    }

    suspend fun saveLabPreset(labKey: String, label: String, summary: String, data: String) {
        fun clean(s: String) = s.trim().replace("\n", " ").replace("\t", " ")
        val id = "${clean(labKey)}_${System.currentTimeMillis()}"
        val line = listOf(id, clean(labKey), clean(label), clean(summary), clean(data)).joinToString("\t")
        if (clean(label).isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_LAB_PRESETS]
                ?.split('\n')
                ?.filter { it.split('\t').size >= 5 }
                ?.toMutableList()
                ?: mutableListOf()
            current.add(0, line)
            prefs[Keys.SAVED_LAB_PRESETS] = current.take(100).joinToString("\n")
        }
    }

    suspend fun renameLabPreset(id: String, newLabel: String) {
        val cleanLabel = newLabel.trim().replace("\n", " ").replace("\t", " ")
        if (cleanLabel.isEmpty()) return
        context.dataStore.edit { prefs ->
            val updated = prefs[Keys.SAVED_LAB_PRESETS]
                ?.split('\n')
                ?.filter { it.isNotBlank() }
                ?.map { line ->
                    val cols = line.split('\t')
                    if (cols.size >= 5 && cols[0] == id) {
                        listOf(cols[0], cols[1], cleanLabel, cols[3], cols[4]).joinToString("\t")
                    } else {
                        line
                    }
                }
                .orEmpty()
            prefs[Keys.SAVED_LAB_PRESETS] = updated.joinToString("\n")
        }
    }

    suspend fun clearLabPresets(labKey: String? = null) {
        context.dataStore.edit { prefs ->
            if (labKey == null) {
                prefs.remove(Keys.SAVED_LAB_PRESETS)
            } else {
                val kept = prefs[Keys.SAVED_LAB_PRESETS]
                    ?.split('\n')
                    ?.filter { it.isNotBlank() }
                    ?.filterNot { line ->
                        val cols = line.split('\t')
                        cols.size >= 2 && cols[1] == labKey
                    }
                    .orEmpty()
                prefs[Keys.SAVED_LAB_PRESETS] = kept.joinToString("\n")
            }
        }
    }

    suspend fun importLabPresets(imported: List<SavedLabPreset>): Int {
        if (imported.isEmpty()) return 0
        fun clean(s: String) = s.trim().replace("\n", " ").replace("\t", " ")
        var addedCount = 0
        context.dataStore.edit { prefs ->
            val currentLines = prefs[Keys.SAVED_LAB_PRESETS]
                ?.split('\n')
                ?.filter { it.split('\t').size >= 5 }
                ?.toMutableList()
                ?: mutableListOf()

            val existingSignatures = currentLines.mapNotNull { line ->
                val cols = line.split('\t')
                if (cols.size >= 5) "${cols[1]}|${cols[2]}|${cols[4]}" else null
            }.toMutableSet()
            val existingIds = currentLines.map { it.substringBefore('\t') }.toMutableSet()

            val newLines = mutableListOf<String>()
            imported.forEachIndexed { idx, p ->
                val labKey = clean(p.labKey)
                val label = clean(p.label)
                val summary = clean(p.summary)
                val data = clean(p.data)
                if (labKey.isNotEmpty() && label.isNotEmpty() && data.isNotEmpty()) {
                    val sig = "$labKey|$label|$data"
                    if (existingSignatures.add(sig)) {
                        var candidateId = clean(p.id).ifEmpty { "${labKey}_${System.currentTimeMillis()}_$idx" }
                        if (!existingIds.add(candidateId)) {
                            candidateId = "${labKey}_${System.currentTimeMillis()}_imp_$idx"
                            existingIds.add(candidateId)
                        }
                        newLines.add(listOf(candidateId, labKey, label, summary, data).joinToString("\t"))
                        addedCount++
                    }
                }
            }
            if (newLines.isNotEmpty()) {
                val combined = (newLines + currentLines).take(100)
                prefs[Keys.SAVED_LAB_PRESETS] = combined.joinToString("\n")
            }
        }
        return addedCount
    }

    suspend fun deleteLabPreset(id: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_LAB_PRESETS]
                ?.split('\n')
                ?.filter { it.isNotBlank() && it.substringBefore('\t') != id }
                .orEmpty()
            prefs[Keys.SAVED_LAB_PRESETS] = current.joinToString("\n")
        }
    }
}

object PresetBackupCodec {
    fun exportToJson(presets: List<SavedLabPreset>): String {
        val array = org.json.JSONArray()
        presets.forEach { preset ->
            val obj = org.json.JSONObject()
            obj.put("id", preset.id)
            obj.put("labKey", preset.labKey)
            obj.put("label", preset.label)
            obj.put("summary", preset.summary)
            obj.put("data", preset.data)
            array.put(obj)
        }
        val root = org.json.JSONObject()
        root.put("version", 1)
        root.put("app", "PerfectSimulator")
        root.put("presets", array)
        return root.toString(2)
    }

    fun parseFromJson(rawJson: String): Result<List<SavedLabPreset>> = runCatching {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "JSON text is empty." }
        val array = when {
            trimmed.startsWith("[") -> org.json.JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val root = org.json.JSONObject(trimmed)
                require(root.has("presets")) { "Missing 'presets' array in JSON." }
                root.getJSONArray("presets")
            }
            else -> throw IllegalArgumentException("Invalid JSON format.")
        }
        val parsed = mutableListOf<SavedLabPreset>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val labKey = obj.optString("labKey", "").trim().replace("\n", " ").replace("\t", " ")
            val label = obj.optString("label", "").trim().replace("\n", " ").replace("\t", " ")
            val summary = obj.optString("summary", "").trim().replace("\n", " ").replace("\t", " ")
            val data = obj.optString("data", "").trim().replace("\n", " ").replace("\t", " ")
            val id = obj.optString("id", "").trim().replace("\n", " ").replace("\t", " ")
            if (labKey.isNotEmpty() && label.isNotEmpty() && data.isNotEmpty()) {
                parsed.add(
                    SavedLabPreset(
                        id = id.ifEmpty { "${labKey}_imp_$i" },
                        labKey = labKey,
                        label = label,
                        summary = summary.ifEmpty { label },
                        data = data
                    )
                )
            }
        }
        require(parsed.isNotEmpty()) { "No valid lab presets found in JSON." }
        parsed
    }
}

