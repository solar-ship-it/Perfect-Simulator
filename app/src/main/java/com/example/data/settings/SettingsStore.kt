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

data class UserSettings(
    val themeMode: AppThemeMode = AppThemeMode.DARK_LAB,
    val symbolStandard: SymbolStandard = SymbolStandard.ANSI,
    val currency: AppCurrency = AppCurrency.BDT,
    val electronFlowMode: Boolean = false,
    val showGrid: Boolean = true,
    val snapToGrid: Boolean = true,
    val autosaveEnabled: Boolean = true,
    val recoveryJson: String? = null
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
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            themeMode = runCatching { AppThemeMode.valueOf(prefs[Keys.THEME] ?: AppThemeMode.DARK_LAB.name) }.getOrDefault(AppThemeMode.DARK_LAB),
            symbolStandard = runCatching { SymbolStandard.valueOf(prefs[Keys.SYMBOL_STD] ?: SymbolStandard.ANSI.name) }.getOrDefault(SymbolStandard.ANSI),
            currency = runCatching { AppCurrency.valueOf(prefs[Keys.CURRENCY] ?: AppCurrency.BDT.name) }.getOrDefault(AppCurrency.BDT),
            electronFlowMode = prefs[Keys.ELECTRON_FLOW] ?: false,
            showGrid = prefs[Keys.SHOW_GRID] ?: true,
            snapToGrid = prefs[Keys.SNAP_GRID] ?: true,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            recoveryJson = prefs[Keys.RECOVERY_JSON]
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
}
