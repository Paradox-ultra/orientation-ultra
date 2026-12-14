package com.paradox.orientationultra.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.paradox.orientationultra.domain.model.AppOrientationRule
import com.paradox.orientationultra.domain.model.OrientationMode
import com.paradox.orientationultra.domain.model.ThemeMode
import com.paradox.orientationultra.domain.model.TileBehavior
import com.paradox.orientationultra.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "orientation_ultra")

/** All settings and app rules, stored locally with DataStore. Nothing here leaves the device. */
class SettingsRepository(context: Context) {
    private val store = context.applicationContext.dataStore

    private object Keys {
        val MANUAL = stringPreferencesKey("manual_mode")
        val FLIPPED = booleanPreferencesKey("manual_flipped")
        val AUTOMATION = booleanPreferencesKey("automation_enabled")
        val DEFAULT = stringPreferencesKey("default_mode")
        val TILE = stringPreferencesKey("tile_behavior")
        val RESTORE = booleanPreferencesKey("restore_after_restart")
        val THEME = stringPreferencesKey("theme_mode")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val SHOW_FG = booleanPreferencesKey("show_foreground_in_diagnostics")
        val RULES = stringSetPreferencesKey("rules")
    }

    val settings: Flow<UserSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            UserSettings(
                manualMode = OrientationMode.fromName(p[Keys.MANUAL])?.takeIf { it != OrientationMode.SYSTEM },
                manualFlipped = p[Keys.FLIPPED] ?: false,
                automationEnabled = p[Keys.AUTOMATION] ?: false,
                defaultMode = OrientationMode.fromName(p[Keys.DEFAULT]) ?: OrientationMode.SYSTEM,
                tileBehavior = TileBehavior.entries.firstOrNull { it.name == p[Keys.TILE] } ?: TileBehavior.FLIP_TOGGLE,
                restoreAfterRestart = p[Keys.RESTORE] ?: true,
                themeMode = ThemeMode.entries.firstOrNull { it.name == p[Keys.THEME] } ?: ThemeMode.DARK,
                onboardingDone = p[Keys.ONBOARDING] ?: false,
                showForegroundInDiagnostics = p[Keys.SHOW_FG] ?: false,
                rules = decodeRules(p[Keys.RULES]),
            )
        }
        .distinctUntilChanged()

    suspend fun setManual(mode: OrientationMode?, flipped: Boolean) = store.edit {
        if (mode == null || mode == OrientationMode.SYSTEM) {
            it.remove(Keys.MANUAL)
            it[Keys.FLIPPED] = false
        } else {
            it[Keys.MANUAL] = mode.name
            it[Keys.FLIPPED] = flipped
        }
    }

    suspend fun setAutomation(enabled: Boolean) = store.edit { it[Keys.AUTOMATION] = enabled }
    suspend fun setDefaultMode(mode: OrientationMode) = store.edit { it[Keys.DEFAULT] = mode.name }
    suspend fun setTileBehavior(behavior: TileBehavior) = store.edit { it[Keys.TILE] = behavior.name }
    suspend fun setRestoreAfterRestart(enabled: Boolean) = store.edit { it[Keys.RESTORE] = enabled }
    suspend fun setTheme(mode: ThemeMode) = store.edit { it[Keys.THEME] = mode.name }
    suspend fun setOnboardingDone(done: Boolean) = store.edit { it[Keys.ONBOARDING] = done }
    suspend fun setShowForegroundInDiagnostics(show: Boolean) = store.edit { it[Keys.SHOW_FG] = show }

    suspend fun upsertRules(rules: List<AppOrientationRule>) = store.edit { p ->
        val map = decodeRules(p[Keys.RULES]).toMutableMap()
        rules.forEach { map[it.packageName] = it }
        p.writeRules(map)
    }

    suspend fun deleteRules(packages: Collection<String>) = store.edit { p ->
        val map = decodeRules(p[Keys.RULES]).toMutableMap()
        packages.forEach { map.remove(it) }
        p.writeRules(map)
    }

    /** "Stop" from the notification: no lock, no rules, no fixed default. */
    suspend fun stopAll() = store.edit {
        it.remove(Keys.MANUAL)
        it[Keys.FLIPPED] = false
        it[Keys.AUTOMATION] = false
        it[Keys.DEFAULT] = OrientationMode.SYSTEM.name
    }

    suspend fun clearAll() = store.edit { it.clear() }

    private fun MutablePreferences.writeRules(map: Map<String, AppOrientationRule>) {
        this[Keys.RULES] = map.values.map { it.encode() }.toSet()
    }

    private fun decodeRules(raw: Set<String>?): Map<String, AppOrientationRule> =
        raw.orEmpty().mapNotNull { AppOrientationRule.decode(it) }.associateBy { it.packageName }
}
