package com.auth.thekami.settings

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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
    ON_LAUNCH(-2, "On launch only"),
    IMMEDIATELY(0, "Immediately"),
    THIRTY_SECONDS(-1, "30 seconds"), // encoded as -1 since it's sub-minute; handled specially
    ONE_MINUTE(1, "1 minute"),
    FIVE_MINUTES(5, "5 minutes");

    companion object {
        fun fromStoredValue(value: Int): AutoLockDuration =
            entries.firstOrNull { it.minutes == value } ?: ONE_MINUTE
    }
}

enum class LockMethod(val label: String) {
    NONE("No app lock"), BIOMETRIC("Biometrics"), DEVICE("Device PIN, pattern or password"),
    SYSTEM("Biometrics or device credential"), PASSWORD("App password"), PIN("PIN")
}

// Keep LIGHT, DARK and SYSTEM as stable keys for existing installations.
enum class AppTheme(val label: String) {
    SYSTEM("Device"), DARK("Dark"), LIGHT("Light");

    fun resolve(systemDark: Boolean): AppTheme = when (this) {
        SYSTEM -> if (systemDark) DARK else LIGHT
        else -> this
    }

    companion object {
        fun fromStored(value: String?): AppTheme = when (value) {
            "TOKYO_NIGHT", "MIDNIGHT_OCEAN", "DARK" -> DARK
            "CAPPADOCIA", "LIGHT" -> LIGHT
            else -> SYSTEM
        }
    }
}
enum class AccountIdentity { LOGO, NAME, LOGO_AND_NAME }
enum class AccountDensity { COMFORTABLE, COMPACT, SPACIOUS }

data class AccountAppearance(
    val identity: AccountIdentity = AccountIdentity.LOGO,
    val density: AccountDensity = AccountDensity.COMFORTABLE,
    val showCurrent: Boolean = true,
    val showNext: Boolean = true,
)

data class AppSettings(
    val allowScreenshots: Boolean = false,
    val hideRecents: Boolean = false,
    val copyHaptics: Boolean = false,
    val lockMethod: LockMethod = LockMethod.NONE,
    val passwordVerifier: String? = null,
    val pinLength: Int = 6,
    val pinBiometric: Boolean = false,
    val autoLockDuration: AutoLockDuration = AutoLockDuration.ONE_MINUTE,
    val theme: AppTheme = AppTheme.SYSTEM,
    val dynamicColor: Boolean = false,
    val accountAppearance: AccountAppearance = AccountAppearance(),
    val sort: AccountSort = AccountSort.MANUAL,
    val showUsername: Boolean = true,
    val onboardingDone: Boolean = false,
    val logoNoticeSeen: Boolean = false,
    val preferredName: String = "",
    val lastBackup: Long = 0L,
    val showGestureHint: Boolean = true,
    val touchFeedback: Boolean = true,
    val showTrashButton: Boolean = true,
    val focusSearch: Boolean = false,
    val minimizeOnCopy: Boolean = false
)

@Singleton
class AppSettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val TOUCH = booleanPreferencesKey("touch_feedback")
        val TRASH_BUTTON = booleanPreferencesKey("home_trash_button")
        val FOCUS_SEARCH = booleanPreferencesKey("focus_search")
        val MINIMIZE_COPY = booleanPreferencesKey("minimize_on_copy")
        val GESTURE_HINT_SEEN = booleanPreferencesKey("gesture_hint_seen")
        val ALLOW_SCREENSHOTS = booleanPreferencesKey("allow_screenshots")
        val HIDE_RECENTS = booleanPreferencesKey("hide_recents")
        val COPY_HAPTICS = booleanPreferencesKey("copy_haptics")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val LOCK = stringPreferencesKey("lock_method")
        val PASSWORD = stringPreferencesKey("password_verifier")
        val PIN_LENGTH = intPreferencesKey("pin_length")
        val PIN_BIO = booleanPreferencesKey("pin_biometric")
        val FAILURES = intPreferencesKey("pin_failures")
        val RETRY = longPreferencesKey("pin_retry")
        val RETRY_ELAPSED = longPreferencesKey("pin_retry_elapsed")
        val RETRY_BOOT = intPreferencesKey("pin_retry_boot")
        val THEME = stringPreferencesKey("theme")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val IDENTITY = stringPreferencesKey("account_identity")
        val DENSITY = stringPreferencesKey("account_density")
        val SHOW_CURRENT = booleanPreferencesKey("show_current_code")
        val SHOW_NEXT = booleanPreferencesKey("show_next_code")
        val SORT = stringPreferencesKey("default_sort")
        val SHOW_USERNAME = booleanPreferencesKey("show_username")
        val ONBOARDING = booleanPreferencesKey("onboarding_done")
        val LOGO_NOTICE_SEEN = booleanPreferencesKey("website_logo_notice_seen_v1")
        val NAME = stringPreferencesKey("preferred_name")
        val LAST_BACKUP = longPreferencesKey("last_backup")
    }

    val settings: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            allowScreenshots = prefs[Keys.ALLOW_SCREENSHOTS] ?: false,
            hideRecents = prefs[Keys.HIDE_RECENTS] ?: false,
            copyHaptics = prefs[Keys.COPY_HAPTICS] ?: false,
            lockMethod = prefs[Keys.LOCK]?.let { value -> LockMethod.entries.find { it.name == value } ?: LockMethod.PASSWORD }
                ?: if (prefs[Keys.BIOMETRIC_LOCK_ENABLED] == true) LockMethod.SYSTEM else LockMethod.NONE,
            passwordVerifier = prefs[Keys.PASSWORD],
            pinLength = if (prefs[Keys.PIN_LENGTH] == 4) 4 else 6,
            pinBiometric = prefs[Keys.PIN_BIO] == true,
            autoLockDuration = AutoLockDuration.fromStoredValue(
                prefs[Keys.AUTO_LOCK_MINUTES] ?: AutoLockDuration.ONE_MINUTE.minutes
            ),
            theme = AppTheme.fromStored(prefs[Keys.THEME]),
            dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: false,
            accountAppearance = AccountAppearance(
                identity = AccountIdentity.entries.find { it.name == prefs[Keys.IDENTITY] } ?: AccountIdentity.LOGO,
                density = AccountDensity.entries.find { it.name == prefs[Keys.DENSITY] } ?: AccountDensity.COMFORTABLE,
                showCurrent = prefs[Keys.SHOW_CURRENT] ?: true,
                showNext = prefs[Keys.SHOW_NEXT] ?: true,
            ),
            sort = AccountSort.entries.find { it.name == prefs[Keys.SORT] } ?: AccountSort.MANUAL,
            showUsername = prefs[Keys.SHOW_USERNAME] ?: true,
            onboardingDone = prefs[Keys.ONBOARDING] ?: false,
            logoNoticeSeen = prefs[Keys.LOGO_NOTICE_SEEN] ?: false,
            preferredName = prefs[Keys.NAME].orEmpty(),
            lastBackup = prefs[Keys.LAST_BACKUP] ?: 0L,
            showGestureHint = prefs[Keys.GESTURE_HINT_SEEN] != true,
            touchFeedback = prefs[Keys.TOUCH] ?: true,
            showTrashButton = prefs[Keys.TRASH_BUTTON] ?: true,
            focusSearch = prefs[Keys.FOCUS_SEARCH] ?: false,
            minimizeOnCopy = prefs[Keys.MINIMIZE_COPY] ?: false
        )
    }

    suspend fun setAllowScreenshots(allowed: Boolean) {
        context.settingsDataStore.edit { it[Keys.ALLOW_SCREENSHOTS] = allowed }
    }

    suspend fun setHideRecents(hidden: Boolean) {
        context.settingsDataStore.edit { it[Keys.HIDE_RECENTS] = hidden }
    }

    suspend fun setTouchFeedback(value: Boolean) { context.settingsDataStore.edit { it[Keys.TOUCH] = value } }
    suspend fun setTrashButton(value: Boolean) { context.settingsDataStore.edit { it[Keys.TRASH_BUTTON] = value } }
    suspend fun setFocusSearch(value: Boolean) { context.settingsDataStore.edit { it[Keys.FOCUS_SEARCH] = value } }
    suspend fun setMinimizeCopy(value: Boolean) { context.settingsDataStore.edit { it[Keys.MINIMIZE_COPY] = value } }
    suspend fun setCopyHaptics(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COPY_HAPTICS] = enabled }
    }

    suspend fun setLock(method: LockMethod, verifier: String? = null, pinLength: Int = 6, biometric: Boolean = false) {
        require((method == LockMethod.PASSWORD || method == LockMethod.PIN) == (verifier != null))
        require(pinLength == 4 || pinLength == 6)
        context.settingsDataStore.edit {
            it[Keys.LOCK] = method.name
            it[Keys.PIN_LENGTH] = pinLength
            it[Keys.PIN_BIO] = method == LockMethod.PIN && biometric
            it.remove(Keys.FAILURES)
            it.remove(Keys.RETRY)
            it.remove(Keys.RETRY_ELAPSED)
            it.remove(Keys.RETRY_BOOT)
            if (verifier == null) it.remove(Keys.PASSWORD) else it[Keys.PASSWORD] = verifier
            it.remove(Keys.BIOMETRIC_LOCK_ENABLED)
        }
    }

    suspend fun setPinBiometric(expected: String, enabled: Boolean) {
        context.settingsDataStore.edit {
            check(it[Keys.LOCK] == LockMethod.PIN.name && it[Keys.PASSWORD] == expected)
            it[Keys.PIN_BIO] = enabled
        }
    }

    // Reserve the attempt before checking so cancellation or restart cannot erase a failure.
    suspend fun reservePinAttempt(expected: String): Long = pinDeadline(expected, reserve = true)

    suspend fun pinDeadline(expected: String, reserve: Boolean = false): Long {
        var blockedUntil = 0L
        context.settingsDataStore.edit {
            check(it[Keys.LOCK] == LockMethod.PIN.name && it[Keys.PASSWORD] == expected)
            val failures = it[Keys.FAILURES] ?: 0
            if (!reserve && failures == 0) return@edit
            val boot = try { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1) }
                catch (_: SecurityException) { -1 }
            val now = SystemClock.elapsedRealtime()
            val until = PinRetry.deadline(failures, it[Keys.RETRY_BOOT], boot, it[Keys.RETRY_ELAPSED],
                now, it[Keys.RETRY], System.currentTimeMillis())
            it.remove(Keys.RETRY)
            it[Keys.RETRY_BOOT] = boot
            if (until > now) {
                it[Keys.RETRY_ELAPSED] = until
                blockedUntil = until
            } else if (reserve) {
                val count = (failures + 1).coerceIn(1, 10)
                it[Keys.FAILURES] = count
                it[Keys.RETRY_ELAPSED] = now + PinRetry.delayMillis(count)
            } else {
                it[Keys.RETRY_ELAPSED] = 0L
            }
        }
        return blockedUntil
    }

    suspend fun pinVerified(expected: String, biometric: Boolean) {
        context.settingsDataStore.edit {
            check(it[Keys.LOCK] == LockMethod.PIN.name && it[Keys.PASSWORD] == expected)
            check(!biometric || it[Keys.PIN_BIO] == true)
            it.remove(Keys.FAILURES)
            it.remove(Keys.RETRY)
            it.remove(Keys.RETRY_ELAPSED)
            it.remove(Keys.RETRY_BOOT)
        }
    }

    suspend fun setAutoLockDuration(duration: AutoLockDuration) {
        context.settingsDataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = duration.minutes }
    }

    suspend fun setTheme(theme: AppTheme) { context.settingsDataStore.edit { it[Keys.THEME] = theme.name } }
    suspend fun setDynamicColor(enabled: Boolean) { context.settingsDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled } }
    suspend fun setIdentity(identity: AccountIdentity) { context.settingsDataStore.edit { it[Keys.IDENTITY] = identity.name } }
    suspend fun setDensity(density: AccountDensity) { context.settingsDataStore.edit { it[Keys.DENSITY] = density.name } }
    suspend fun setShowCurrent(show: Boolean) { context.settingsDataStore.edit { it[Keys.SHOW_CURRENT] = show } }
    suspend fun setShowNext(show: Boolean) { context.settingsDataStore.edit { it[Keys.SHOW_NEXT] = show } }
    suspend fun setSort(sort: AccountSort) { context.settingsDataStore.edit { it[Keys.SORT] = sort.name } }
    suspend fun selectManualOrder(): AccountSort? {
        var previous: AccountSort? = null
        context.settingsDataStore.edit { prefs ->
            previous = AccountSort.entries.find { it.name == prefs[Keys.SORT] && it != AccountSort.MANUAL }
            if (previous != null) prefs[Keys.SORT] = AccountSort.MANUAL.name
        }
        return previous
    }

    suspend fun restoreSortIfManual(previous: AccountSort) {
        context.settingsDataStore.edit { prefs ->
            if (prefs[Keys.SORT] == AccountSort.MANUAL.name) prefs[Keys.SORT] = previous.name
        }
    }
    suspend fun setShowUsername(show: Boolean) { context.settingsDataStore.edit { it[Keys.SHOW_USERNAME] = show } }

    suspend fun acknowledgeLogoNotice() {
        context.settingsDataStore.edit { it[Keys.LOGO_NOTICE_SEEN] = true }
    }

    suspend fun completeOnboarding(name: String) {
        context.settingsDataStore.edit {
            it[Keys.NAME] = name.trim().take(64)
            it[Keys.ONBOARDING] = true
        }
    }

    suspend fun recordBackup() { context.settingsDataStore.edit { it[Keys.LAST_BACKUP] = System.currentTimeMillis() } }
    suspend fun dismissGestureHint() { context.settingsDataStore.edit { it[Keys.GESTURE_HINT_SEEN] = true } }
}
