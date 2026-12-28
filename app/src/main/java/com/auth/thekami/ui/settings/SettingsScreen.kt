package com.auth.thekami.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
    INDEX(R.string.settings_title), GENERAL(R.string.general_title), APPEARANCE(R.string.theme_label),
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
                   onReorder: () -> Unit, startPage: SettingsPage = SettingsPage.INDEX,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    var page by rememberSaveable { mutableStateOf(startPage) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    val pages = rememberSaveableStateHolder()
    fun closeSearch() {
        keyboard?.hide()
        searching = false
        pages.removeState("search")
    }
    fun navigateUp() {
        if (page == SettingsPage.INDEX && searching) closeSearch()
        else if (page == SettingsPage.SHORTCUTS && selected == null) page = SettingsPage.GENERAL
        else if (page == SettingsPage.FAQ && selected == null) page = SettingsPage.HELP
        else if (page == SettingsPage.INDEX || startPage != SettingsPage.INDEX) onBack()
        else { page = SettingsPage.INDEX; selected = null }
    }
    BackHandler(page != SettingsPage.INDEX || searching) { navigateUp() }
    var pending by remember { mutableStateOf<LockMethod?>(null) }
    var needsCurrentPassword by remember { mutableStateOf(false) }
    var currentPassword by remember { mutableStateOf<String?>(null) }
    fun clear() { pending = null; currentPassword = null; needsCurrentPassword = false }
    fun choose(method: LockMethod) {
        pending = method
        needsCurrentPassword = settings.lockMethod == LockMethod.PASSWORD
        if (!needsCurrentPassword && method != LockMethod.PASSWORD) {
            viewModel.lock(null, null, method)
            clear()
        }
    }

    if (searching && page == SettingsPage.INDEX) {
        pages.SaveableStateProvider("search") {
            SettingsSearch(settings, ::closeSearch,
                open = { destination, target -> keyboard?.hide(); selected = target; page = destination },
                backup = { keyboard?.hide(); onBackup(it) }, about = { keyboard?.hide(); onAbout() })
        }
        return
    }
    pages.SaveableStateProvider(page.name) {
        VaultPage(stringResource(page.title), ::navigateUp, close = page == SettingsPage.INDEX, actions = {
            if (page == SettingsPage.INDEX) SettingsSearchButton { searching = true }
        }) {
            when (page) {
                SettingsPage.INDEX -> SettingsIndex({ onBackup(null) }, { page = it }, onAbout)
                SettingsPage.FAQ -> OfflineGuide()
                SettingsPage.HELP -> SupportIndex { selected = null; page = SettingsPage.FAQ }
                SettingsPage.UPDATES -> UpdatePreferences()
                SettingsPage.APPEARANCE -> AppearancePreferences(settings, selected, busy, viewModel)
                SettingsPage.GENERAL -> GeneralPreferences(settings, selected, busy, viewModel, onReorder) {
                    selected = null
                    page = SettingsPage.SHORTCUTS
                }
                SettingsPage.SHORTCUTS -> ShortcutPreferences()
                SettingsPage.SECURITY -> SecurityPreferences(settings, selected, busy, viewModel, ::choose)
            }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }

    pending?.let { method ->
        if (needsCurrentPassword) PasswordDialog(stringResource(R.string.confirm_current), false, ::clear) { entered ->
            if (method == LockMethod.PASSWORD) { currentPassword = entered; needsCurrentPassword = false }
            else { viewModel.lock(settings.passwordVerifier ?: "", entered, method); clear() }
        } else if (method == LockMethod.PASSWORD) PasswordDialog(stringResource(R.string.set_password), true, ::clear) { password ->
            viewModel.lock(settings.passwordVerifier, currentPassword, LockMethod.PASSWORD, password)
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
        PreferenceDivider()
        PreferenceAnchor("onlineLogos", selected) {
            Toggle(stringResource(R.string.online_logos), settings.accountAppearance.onlineLogos, !busy, viewModel::onlineLogos,
                summary = stringResource(R.string.online_logos_hint))
        }
    }
}

@Composable
private fun GeneralPreferences(settings: AppSettings, selected: String?, busy: Boolean, viewModel: SettingsViewModel,
                               onReorder: () -> Unit, onShortcuts: () -> Unit) {
    val context = LocalContext.current
    PreferenceGroup(stringResource(R.string.list_group), stringResource(R.string.sort_hint)) {
        PreferenceAnchor("sort", selected) {
            PreferenceChoice(stringResource(R.string.setting_sort), settings.sort, AccountSort.entries, { context.getString(it.sortLabel) }, !busy, viewModel::sort)
        }
        PreferenceDivider()
        PreferenceAnchor("reorder", selected) {
            PreferenceLink(stringResource(R.string.reorder_accounts), stringResource(R.string.reorder_summary), enabled = !busy, onOpen = onReorder)
        }
        PreferenceDivider()
        PreferenceAnchor("username", selected) {
            Toggle(stringResource(R.string.setting_username), settings.showUsername, !busy, viewModel::showUsername,
                summary = stringResource(R.string.usernames_hint))
        }
    }
    PreferenceGroup(stringResource(R.string.visibility_group), stringResource(R.string.visibility_hint)) {
        PreferenceAnchor("current", selected) { Toggle(stringResource(R.string.setting_current), settings.accountAppearance.showCurrent, !busy, viewModel::showCurrent) }
        PreferenceDivider()
        PreferenceAnchor("next", selected) { Toggle(stringResource(R.string.setting_next), settings.accountAppearance.showCurrent && settings.accountAppearance.showNext,
            !busy && settings.accountAppearance.showCurrent, viewModel::showNext,
            summary = stringResource(R.string.next_visibility_hint)) }
    }
    PreferenceGroup(stringResource(R.string.interaction_group), stringResource(R.string.card_gestures)) {
        PreferenceAnchor("trashButton", selected) {
            Toggle(stringResource(R.string.show_trash_button), settings.showTrashButton, !busy, viewModel::trashButton)
        }
        PreferenceDivider()
        PreferenceAnchor("focus", selected) { Toggle(stringResource(R.string.focus_search), settings.focusSearch, !busy, viewModel::focusSearch) }
        PreferenceDivider()
        PreferenceAnchor("minimize", selected) { Toggle(stringResource(R.string.minimize_copy), settings.minimizeOnCopy, !busy, viewModel::minimizeCopy) }
        PreferenceDivider()
        PreferenceAnchor("touch", selected) { Toggle(stringResource(R.string.touch_feedback), settings.touchFeedback, !busy, viewModel::touchFeedback,
            summary = stringResource(R.string.touch_hint)) }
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
                                choose: (LockMethod) -> Unit) {
    val available = BiometricAuthenticator.available(LocalContext.current)
    PreferenceGroup(stringResource(R.string.lock_group), stringResource(R.string.lock_hint)) {
        PreferenceAnchor("lock", selected) {
            PreferenceChoice(stringResource(R.string.setting_method), settings.lockMethod,
                listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD,
                { it.label }, !busy, choose)
        }
        if (settings.lockMethod != LockMethod.NONE) {
            PreferenceDivider()
            PreferenceAnchor("relock", selected) {
                PreferenceChoice(stringResource(R.string.setting_duration), settings.autoLockDuration, AutoLockDuration.entries,
                    { it.label }, !busy, viewModel::duration)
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
