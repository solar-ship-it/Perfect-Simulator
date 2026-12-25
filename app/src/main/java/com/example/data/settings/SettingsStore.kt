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
    val favoriteIcIds: Set<String> = emptySet()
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
}
