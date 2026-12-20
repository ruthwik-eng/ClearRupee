package com.clearrupee.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.clearrupee.app.domain.model.QuickPreset
import com.clearrupee.app.domain.model.ThemeMode
import com.clearrupee.app.domain.model.UserPreferences
import com.clearrupee.app.domain.util.BillingCycle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_preferences")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val LOCK_GRACE_SECONDS = intPreferencesKey("lock_grace_seconds")
        val HIDE_BALANCES = booleanPreferencesKey("hide_balances")
        val EMAIL_SYNC_ENABLED = booleanPreferencesKey("email_sync_enabled")
        val EMAIL_LAST_SYNC_MILLIS = longPreferencesKey("email_last_sync_millis")
        val EMAIL_LAST_SYNC_STATUS = stringPreferencesKey("email_last_sync_status")
        val EMAIL_LOOKBACK_DAYS = intPreferencesKey("email_lookback_days")
        val QUICK_PRESETS_JSON = stringPreferencesKey("quick_presets_json")
        val CYCLE_START_DAY = intPreferencesKey("cycle_start_day")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            themeMode = ThemeMode.fromKey(prefs[Keys.THEME_MODE]),
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            lockGraceSeconds = prefs[Keys.LOCK_GRACE_SECONDS] ?: 60,
            hideBalances = prefs[Keys.HIDE_BALANCES] ?: false,
            emailSyncEnabled = prefs[Keys.EMAIL_SYNC_ENABLED] ?: false,
            emailLastSyncMillis = prefs[Keys.EMAIL_LAST_SYNC_MILLIS] ?: 0L,
            emailLastSyncStatus = prefs[Keys.EMAIL_LAST_SYNC_STATUS] ?: "",
            emailLookbackDays = prefs[Keys.EMAIL_LOOKBACK_DAYS] ?: 30,
            quickPresets = QuickPreset.decodeList(prefs[Keys.QUICK_PRESETS_JSON]),
            cycleStartDay = BillingCycle.normalizeStartDay(prefs[Keys.CYCLE_START_DAY] ?: 1)
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setLockGraceSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.LOCK_GRACE_SECONDS] = seconds }
    }

    suspend fun setHideBalances(hide: Boolean) {
        context.dataStore.edit { it[Keys.HIDE_BALANCES] = hide }
    }

    suspend fun setEmailSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.EMAIL_SYNC_ENABLED] = enabled }
    }

    suspend fun setEmailLookbackDays(days: Int) {
        context.dataStore.edit { it[Keys.EMAIL_LOOKBACK_DAYS] = days }
    }

    suspend fun updateEmailSyncStatus(millis: Long?, status: String) {
        context.dataStore.edit {
            if (millis != null) {
                it[Keys.EMAIL_LAST_SYNC_MILLIS] = millis
            }
            it[Keys.EMAIL_LAST_SYNC_STATUS] = status
        }
    }

    suspend fun resetEmailSyncState() {
        context.dataStore.edit {
            it[Keys.EMAIL_SYNC_ENABLED] = false
            it[Keys.EMAIL_LAST_SYNC_MILLIS] = 0L
            it[Keys.EMAIL_LAST_SYNC_STATUS] = ""
        }
    }

    suspend fun saveQuickPresets(presets: List<QuickPreset>) {
        context.dataStore.edit {
            it[Keys.QUICK_PRESETS_JSON] = QuickPreset.encodeList(presets)
        }
    }

    suspend fun setCycleStartDay(day: Int) {
        context.dataStore.edit {
            it[Keys.CYCLE_START_DAY] = BillingCycle.normalizeStartDay(day)
        }
    }
}
