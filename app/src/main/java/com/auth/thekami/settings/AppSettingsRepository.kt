package com.auth.thekami.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kami_auth_settings"
)

enum class AutoLockDuration(val minutes: Int, val label: String) {
    IMMEDIATELY(0, "Immediately"),
    THIRTY_SECONDS(-1, "30 seconds"), // encoded as -1 since it's sub-minute; handled specially
    ONE_MINUTE(1, "1 minute"),
    FIVE_MINUTES(5, "5 minutes");

    companion object {
        fun fromStoredValue(value: Int): AutoLockDuration =
            entries.firstOrNull { it.minutes == value } ?: ONE_MINUTE
    }
}

data class AppSettings(
    val allowScreenshots: Boolean = true,
    val biometricLockEnabled: Boolean = false,
    val autoLockDuration: AutoLockDuration = AutoLockDuration.ONE_MINUTE
)

@Singleton
class AppSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            allowScreenshots = prefs[Keys.ALLOW_SCREENSHOTS] ?: true,
            biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
            autoLockDuration = AutoLockDuration.fromStoredValue(
                prefs[Keys.AUTO_LOCK_MINUTES] ?: AutoLockDuration.ONE_MINUTE.minutes
            )
        )
    }

    suspend fun setAllowScreenshots(allowed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALLOW_SCREENSHOTS] = allowed }
    }

    suspend fun setBiometricLockEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.BIOMETRIC_LOCK_ENABLED] = enabled }
    }

    suspend fun setAutoLockDuration(duration: AutoLockDuration) {
        context.settingsDataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = duration.minutes }
    }
}
