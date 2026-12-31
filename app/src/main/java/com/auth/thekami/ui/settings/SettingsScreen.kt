package com.auth.thekami.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.R
import com.auth.thekami.fileio.PasswordDialog
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.settings.LockMethod
import com.auth.thekami.ui.components.*
import com.auth.thekami.ui.otplist.sortLabel
import com.auth.thekami.updates.*

internal enum class SettingsPage(val title: Int) {
    INDEX(R.string.settings_title), SEARCH(R.string.search_settings), GENERAL(R.string.general_title), APPEARANCE(R.string.theme_label),
    SECURITY(R.string.title_security), SHORTCUTS(R.string.setting_shortcuts), HELP(R.string.support_group),
    FAQ(R.string.faq_title), UPDATES(R.string.app_updates)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PreferenceAnchor(id: String, selected: String?,
                              body: @Composable ColumnScope.() -> Unit) {
    val anchor = remember { BringIntoViewRequester() }
    val highlighted = id == selected
    LaunchedEffect(highlighted) {
        if (highlighted) {
            withFrameNanos { }
            anchor.bringIntoView()
        }
    }
    Surface(Modifier.fillMaxWidth().bringIntoViewRequester(anchor), shape = MaterialTheme.shapes.medium,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent) {
        Column(content = body)
    }
}

@Composable
internal fun SettingsScreen(settings: AppSettings, onBack: () -> Unit, onAbout: () -> Unit, onBackup: (String?) -> Unit,
                   onReorder: () -> Unit, open: (SettingsPage, String?) -> Unit,
                   page: SettingsPage = SettingsPage.INDEX, selected: String? = null,
                   menuSwipe: Modifier = Modifier,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    if (page == SettingsPage.INDEX) {
        SettingsMenu(menuSwipe, search = { open(SettingsPage.SEARCH, null) }) {
            VaultPage(stringResource(page.title), onBack, close = true) {
                SettingsIndex(onBackup, { open(it, null) }, onAbout)
                Spacer(Modifier.height(84.dp))
            }
        }
        return
    }
    var pending by remember { mutableStateOf<LockMethod?>(null) }
    var needsCurrentPassword by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf<String?>(null) }
    var verifyLock by remember { mutableStateOf(false) }
    var biometricChange by remember { mutableStateOf<Boolean?>(null) }
    fun clear() { pending = null; currentPassword = null; needsCurrentPassword = false; verifyLock = false; biometricChange = null }
    fun choose(method: LockMethod) {
        pending = method
        needsCurrentPassword = settings.lockMethod == LockMethod.PASSWORD
        verifyLock = settings.lockMethod != LockMethod.NONE && !needsCurrentPassword
        if (!verifyLock && !needsCurrentPassword && method != LockMethod.PASSWORD && method != LockMethod.PIN) {
            viewModel.lock(null, null, method)
            clear()
        }
    }

    // Read the live flag on every exit, including a swipe started before Save.
    val safeBack: () -> Unit = { if (!viewModel.busy.value) onBack() }
    BackHandler(onBack = safeBack)
    VaultPage(stringResource(page.title), safeBack) {
        when (page) {
            SettingsPage.INDEX, SettingsPage.SEARCH -> Unit
            SettingsPage.FAQ -> OfflineGuide()
            SettingsPage.HELP -> SupportIndex { open(SettingsPage.FAQ, null) }
            SettingsPage.UPDATES -> UpdatePreferences()
            SettingsPage.APPEARANCE -> AppearancePreferences(settings, selected, busy, viewModel)
            SettingsPage.GENERAL -> GeneralPreferences(settings, selected, busy, viewModel, onReorder) {
                open(SettingsPage.SHORTCUTS, null)
            }
            SettingsPage.SHORTCUTS -> ShortcutPreferences()
            SettingsPage.SECURITY -> SecurityPreferences(settings, selected, busy, viewModel, ::choose) {
                biometricChange = it; verifyLock = true
            }
        }
    }
    if (busy && page == SettingsPage.SECURITY) {
        AlertDialog(onDismissRequest = {}, confirmButton = {},
            title = { Text(stringResource(R.string.settings_saving)) },
            text = { LinearProgressIndicator(Modifier.fillMaxWidth()) })
    }
    error?.let { message ->
        AlertDialog(onDismissRequest = viewModel::clearError, text = { Text(message) },
            confirmButton = { TextButton(viewModel::clearError) { Text(stringResource(android.R.string.ok)) } })
    }

    if (verifyLock) {
        com.auth.thekami.fileio.TransferUnlock(hiltViewModel(), ::clear) {
            verifyLock = false
            val bio = biometricChange
            val method = pending
            if (bio != null) {
                settings.passwordVerifier?.let { viewModel.pinBiometric(it, bio) }
                clear()
            } else if (method != null && method != LockMethod.PASSWORD && method != LockMethod.PIN) {
                viewModel.lock(null, null, method); clear()
            }
        }
    } else pending?.let { method ->
        if (needsCurrentPassword) PasswordDialog(stringResource(R.string.confirm_current), false, ::clear) { entered ->
            if (method == LockMethod.PASSWORD || method == LockMethod.PIN) { currentPassword = entered; needsCurrentPassword = false }
            else { viewModel.lock(settings.passwordVerifier ?: "", entered, method); clear() }
        } else if (method == LockMethod.PIN) com.auth.thekami.ui.lock.CreatePin(::clear) { pin ->
            viewModel.lock(settings.passwordVerifier.takeIf { settings.lockMethod == LockMethod.PASSWORD }, currentPassword,
                LockMethod.PIN, pin, settings.pinBiometric)
            clear()
        } else if (method == LockMethod.PASSWORD) PasswordDialog(stringResource(R.string.set_password), true, ::clear) { password ->
            viewModel.lock(settings.passwordVerifier.takeIf { settings.lockMethod == LockMethod.PASSWORD }, currentPassword, LockMethod.PASSWORD, password)
            clear()
        }
    }
}

@Composable
private fun UpdatePreferences() {
    val context = LocalContext.current
    UpdatePromptTarget(checkOnResume = false)
    val updates = LocalUpdates.current
    val checking = updates.status == CheckStatus.CHECKING
    PreferenceGroup(stringResource(if (updates.play) R.string.play_channel else R.string.github_channel),
        stringResource(if (updates.play) R.string.play_explanation else R.string.github_explanation)) {
        Toggle(stringResource(R.string.auto_checks), updates.automatic, true, updates::setAutomaticChecks)
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.check_now), enabled = !checking) { updates.check(manual = true) }
        PreferenceDivider()
        PreferenceLink(stringResource(if (updates.play) R.string.open_play else R.string.open_release)) {
            context.openPublicPage(if (updates.play) PlayListing else ReleasePage, updates.play)
        }
    }
    when (updates.status) {
        CheckStatus.CHECKING -> LinearProgressIndicator(Modifier.fillMaxWidth())
        CheckStatus.CURRENT -> Text(stringResource(R.string.update_current))
        CheckStatus.FAILED -> Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
        CheckStatus.AVAILABLE -> Text(stringResource(R.string.update_available))
        else -> Unit
    }
}

@Composable
private fun AppearancePreferences(settings: AppSettings, selected: String?, busy: Boolean, viewModel: SettingsViewModel) {
    val context = LocalContext.current
    PreferenceCard {
        PreferenceAnchor("theme", selected) {
            PreferenceChoice(stringResource(R.string.setting_theme), settings.theme, AppTheme.entries,
                { it.label }, !busy, viewModel::theme)
        }
        if (android.os.Build.VERSION.SDK_INT >= 31) {
            PreferenceDivider()
            PreferenceAnchor("dynamic", selected) {
                Toggle(stringResource(R.string.setting_dynamic), settings.dynamicColor, !busy, viewModel::dynamicColor,
                    summary = stringResource(R.string.wallpaper_hint))
            }
        }
    }
    PreferenceGroup(stringResource(R.string.cards_group)) {
        PreferenceAnchor("identity", selected) {
            PreferenceChoice(stringResource(R.string.setting_identity), settings.accountAppearance.identity, AccountIdentity.entries,
                label = { identity -> when (identity) {
                    AccountIdentity.LOGO -> context.getString(R.string.identity_large)
                    AccountIdentity.NAME -> context.getString(R.string.identity_name)
                    AccountIdentity.LOGO_AND_NAME -> context.getString(R.string.identity_small)
                } }, enabled = !busy, onSelect = viewModel::identity)
        }
        PreferenceDivider()
        PreferenceAnchor("density", selected) {
            PreferenceChoice(stringResource(R.string.setting_density), settings.accountAppearance.density, AccountDensity.entries,
                label = { it.name.lowercase().replaceFirstChar { ch -> ch.uppercase() } }, enabled = !busy, onSelect = viewModel::density)
        }
        PreferenceDivider()
        PreferenceAnchor("packs", selected) { com.auth.thekami.icons.IconPackPreference() }
    }
}

@Composable
private fun GeneralPreferences(settings: AppSettings, selected: String?, busy: Boolean, viewModel: SettingsViewModel,
                               onReorder: () -> Unit, onShortcuts: () -> Unit) {
    val context = LocalContext.current
    PreferenceGroup(stringResource(R.string.list_group)) {
        PreferenceAnchor("sort", selected) {
            PreferenceChoice(stringResource(R.string.setting_sort), settings.sort, AccountSort.entries, { context.getString(it.sortLabel) }, !busy, viewModel::sort)
        }
        PreferenceDivider()
        PreferenceAnchor("reorder", selected) {
            PreferenceLink(stringResource(R.string.reorder_accounts), enabled = !busy, onOpen = onReorder)
        }
        PreferenceDivider()
        PreferenceAnchor("username", selected) {
            Toggle(stringResource(R.string.setting_username), settings.showUsername, !busy, viewModel::showUsername)
        }
    }
    PreferenceGroup(stringResource(R.string.visibility_group)) {
        PreferenceAnchor("current", selected) { Toggle(stringResource(R.string.setting_current), settings.accountAppearance.showCurrent, !busy, viewModel::showCurrent) }
        PreferenceDivider()
        PreferenceAnchor("next", selected) { Toggle(stringResource(R.string.setting_next), settings.accountAppearance.showCurrent && settings.accountAppearance.showNext,
            !busy && settings.accountAppearance.showCurrent, viewModel::showNext) }
    }
    PreferenceGroup(stringResource(R.string.interaction_group)) {
        PreferenceAnchor("trashButton", selected) {
            Toggle(stringResource(R.string.show_trash_button), settings.showTrashButton, !busy, viewModel::trashButton)
        }
        PreferenceDivider()
        PreferenceAnchor("focus", selected) { Toggle(stringResource(R.string.focus_search), settings.focusSearch, !busy, viewModel::focusSearch) }
        PreferenceDivider()
        PreferenceAnchor("minimize", selected) { Toggle(stringResource(R.string.minimize_copy), settings.minimizeOnCopy, !busy, viewModel::minimizeCopy) }
        PreferenceDivider()
        PreferenceAnchor("touch", selected) { Toggle(stringResource(R.string.touch_feedback), settings.touchFeedback, !busy, viewModel::touchFeedback) }
        PreferenceDivider()
        PreferenceAnchor("haptics", selected) { Toggle(stringResource(R.string.setting_haptics), settings.copyHaptics, !busy, viewModel::copyHaptics) }
        PreferenceDivider()
        PreferenceLink(stringResource(R.string.setting_shortcuts), onOpen = onShortcuts)
    }
}

@Composable
private fun ShortcutPreferences() {
    PreferenceGroup(stringResource(R.string.tiles_group), stringResource(R.string.tiles_hint)) {
        PreferenceRow(stringResource(R.string.app_name), stringResource(R.string.tile_add_hint),
            icon = { Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_keytail_add), null) })
    }
}

@Composable
private fun SecurityPreferences(settings: AppSettings, selected: String?, busy: Boolean, viewModel: SettingsViewModel,
                                choose: (LockMethod) -> Unit, biometric: (Boolean) -> Unit) {
    val available = BiometricAuthenticator.available(LocalContext.current)
    PreferenceGroup(stringResource(R.string.lock_group), stringResource(R.string.lock_hint)) {
        PreferenceAnchor("lock", selected) {
            PreferenceChoice(stringResource(R.string.setting_method), settings.lockMethod,
                listOf(LockMethod.NONE, LockMethod.PIN, LockMethod.PASSWORD) + available.sortedBy { it.ordinal },
                { it.label }, !busy, choose)
        }
        if (settings.lockMethod != LockMethod.NONE) {
            PreferenceDivider()
            PreferenceAnchor("relock", selected) {
                PreferenceChoice(stringResource(R.string.setting_duration), settings.autoLockDuration, AutoLockDuration.entries,
                    { it.label }, !busy, viewModel::duration)
            }
        }
        if (settings.lockMethod == LockMethod.PIN) {
            PreferenceDivider()
            PreferenceAnchor("pin", selected) {
                PreferenceLink(stringResource(R.string.change_pin), enabled = !busy) { choose(LockMethod.PIN) }
            }
            if (settings.pinBiometric || LockMethod.BIOMETRIC in available) {
                PreferenceDivider()
                Toggle(stringResource(R.string.pin_bio), settings.pinBiometric, !busy, biometric,
                    summary = stringResource(R.string.bio_summary))
            }
        }
        if (settings.lockMethod == LockMethod.PASSWORD) {
            PreferenceDivider()
            PreferenceAnchor("password", selected) {
                PreferenceLink(stringResource(R.string.setting_password), enabled = !busy) { choose(LockMethod.PASSWORD) }
            }
        }
    }
    PreferenceGroup(stringResource(R.string.privacy_group)) {
        PreferenceAnchor("capture", selected) {
            Toggle(stringResource(R.string.setting_capture), !settings.allowScreenshots, !busy, { viewModel.screenshots(!it) },
                summary = stringResource(R.string.capture_hint))
        }
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            PreferenceDivider()
            PreferenceAnchor("recents", selected) {
                Toggle(stringResource(R.string.setting_recents), settings.hideRecents || !settings.allowScreenshots,
                    !busy && settings.allowScreenshots, viewModel::recents,
                    summary = if (!settings.allowScreenshots) stringResource(R.string.recents_hint) else null)
            }
        }
    }
}
