package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.ui.otplist.sortLabel
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.components.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.auth.thekami.R
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.fileio.PasswordDialog
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.settings.LockMethod
import com.auth.thekami.updates.*

internal enum class SettingsPage(val title: Int) {
    INDEX(R.string.settings_title), GENERAL(R.string.general_title), APPEARANCE(R.string.appearance_title),
    SECURITY(R.string.title_security), SHORTCUTS(R.string.setting_shortcuts), HELP(R.string.support_group),
    FAQ(R.string.faq_title), UPDATES(R.string.app_updates)
}

private data class PreferenceTarget(val id: String, val label: Int, val page: SettingsPage, val keywords: String)
private val preferenceTargets = listOf(
    PreferenceTarget("lock", R.string.setting_method, SettingsPage.SECURITY, "app lock biometric fingerprint face password device credential pin"),
    PreferenceTarget("password", R.string.setting_password, SettingsPage.SECURITY, "update password"),
    PreferenceTarget("relock", R.string.setting_duration, SettingsPage.SECURITY, "automatic timeout background immediate seconds"),
    PreferenceTarget("capture", R.string.setting_capture, SettingsPage.SECURITY, "screen capture privacy"),
    PreferenceTarget("recents", R.string.setting_recents, SettingsPage.SECURITY, "background recent apps screenshot privacy"),
    PreferenceTarget("theme", R.string.setting_theme, SettingsPage.APPEARANCE, "TheKami Dark Light Tokyo Night Cappadocia Midnight Ocean system palette appearance"),
    PreferenceTarget("help", R.string.support_group, SettingsPage.HELP, "offline help guide how to use KamiAuth blog troubleshooting instructions"),
    PreferenceTarget("faq", R.string.faq_title, SettingsPage.FAQ, "help support code not working"),
    PreferenceTarget("updates", R.string.app_updates, SettingsPage.UPDATES, "automatic checks release github play store version"),
    PreferenceTarget("touch", R.string.touch_feedback, SettingsPage.GENERAL, "scroll haptic vibration add"),
    PreferenceTarget("focus", R.string.focus_search, SettingsPage.GENERAL, "keyboard start search"),
    PreferenceTarget("minimize", R.string.minimize_copy, SettingsPage.GENERAL, "background clipboard"),
    PreferenceTarget("dynamic", R.string.setting_dynamic, SettingsPage.APPEARANCE, "dynamic color material you"),
    PreferenceTarget("identity", R.string.setting_identity, SettingsPage.APPEARANCE, "issuer logo name"),
    PreferenceTarget("packs", R.string.icon_packs, SettingsPage.APPEARANCE, "aegis zip logo import remove"),
    PreferenceTarget("density", R.string.setting_density, SettingsPage.APPEARANCE, "density compact comfortable spacious"),
    PreferenceTarget("current", R.string.setting_current, SettingsPage.GENERAL, "visibility hide code privacy"),
    PreferenceTarget("next", R.string.setting_next, SettingsPage.GENERAL, "visibility preview hide code privacy"),
    PreferenceTarget("sort", R.string.setting_sort, SettingsPage.GENERAL, "issuer service frequently recently used newest oldest custom order A-Z Z-A account name"),
    PreferenceTarget("reorder", R.string.reorder_accounts, SettingsPage.GENERAL, "manual custom order drag cards rearrange move sort"),
    PreferenceTarget("username", R.string.setting_username, SettingsPage.GENERAL, "username account identifier email"),
    PreferenceTarget("haptics", R.string.setting_haptics, SettingsPage.GENERAL, "haptic feedback vibration clipboard touch"),
    PreferenceTarget("shortcuts", R.string.setting_shortcuts, SettingsPage.SHORTCUTS, "general tiles scan add")
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsSearch(settings: AppSettings, close: () -> Unit, open: (SettingsPage, String?) -> Unit,
                           backup: (String?) -> Unit, about: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = rememberScrollState()
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val touch = LocalTouch.current
    LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
    LaunchedEffect(query) { scroll.scrollTo(0) }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = PageWidth).fillMaxSize().padding(horizontal = PageGutter)) {
            OutlinedTextField(query, { query = it.take(128) },
                Modifier.padding(top = 10.dp).fillMaxWidth().focusRequester(focus),
                singleLine = true, shape = RoundedCornerShape(16.dp),
                placeholder = { Text(stringResource(R.string.search_settings), maxLines = 1) },
                leadingIcon = { Icon(Icons.Default.Search, null, Modifier.size(20.dp)) },
                trailingIcon = {
                    IconButton({
                        if (query.isEmpty()) close() else {
                            query = ""
                            focus.requestFocus()
                            keyboard?.show()
                        }
                    }) {
                        Icon(Icons.Default.Close, stringResource(if (query.isEmpty()) R.string.close_search else R.string.clear_search), Modifier.size(18.dp))
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceContainerHigh, unfocusedContainerColor = colors.surfaceContainerHigh,
                    focusedBorderColor = colors.outline, unfocusedBorderColor = colors.outlineVariant,
                    focusedLeadingIconColor = colors.onSurfaceVariant, focusedTrailingIconColor = colors.onSurfaceVariant))

            Column(Modifier.fillMaxWidth().weight(1f).scrollFeedback().verticalScroll(scroll).padding(vertical = 18.dp)) {
                if (query.isBlank()) {
                    Text(stringResource(R.string.settings_suggestions), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Suggestion(R.string.settings_data_short) { backup(null) }
                        Suggestion(R.string.settings_local_backup) { backup("create") }
                        Suggestion(R.string.title_security) { open(SettingsPage.SECURITY, null) }
                        Suggestion(R.string.theme_label) { open(SettingsPage.APPEARANCE, null) }
                    }
                } else {
                    val words = remember(query) { query.trim().replace('–', '-').split(Regex("\\s+")) }
                    fun matches(terms: String) = words.all { terms.contains(it, ignoreCase = true) }
                    val results = preferenceTargets.filter { target ->
                        matches("${context.getString(target.label)} ${context.getString(target.page.title)} ${target.keywords}") &&
                            (target.id != "password" || settings.lockMethod == LockMethod.PASSWORD) &&
                            (target.id != "dynamic" || (android.os.Build.VERSION.SDK_INT >= 31 && settings.theme == AppTheme.SYSTEM)) &&
                            (target.id != "recents" || android.os.Build.VERSION.SDK_INT >= 33) &&
                            (target.id != "relock" || settings.lockMethod != LockMethod.NONE)
                    }
                    val data = stringResource(R.string.title_data_backup)
                    val backupTargets = listOf("import" to R.string.backup_import, "export" to R.string.backup_export,
                        "create" to R.string.backup_create, "restore" to R.string.backup_restore,
                        "trash" to R.string.backup_trash, "duplicates" to R.string.backup_duplicates)
                        .filter { (id, title) -> matches("$data ${context.getString(title)} " + when (id) {
                            "import" -> "accounts file QR andOTP link HTML Ente Aegis supported formats gallery Bitwarden CSV JSON TXT 2FAS Proton FreeOTP"
                            "export" -> "accounts QR transfer plaintext JSON TXT"
                            "create", "restore" -> "local encrypted kami"
                            "trash" -> "recently deleted"
                            else -> "duplicate accounts"
                        }) }
                    val showAbout = matches("${stringResource(R.string.title_about)} ${stringResource(R.string.privacy_policy)} ${stringResource(R.string.terms_of_service)} licenses credits version build")
                    if (!showAbout && results.isEmpty() && backupTargets.isEmpty()) {
                        Text(stringResource(R.string.no_settings), color = colors.onSurfaceVariant)
                    } else Surface(shape = MaterialTheme.shapes.large, color = colors.surfaceContainerHigh) {
                        Column {
                            results.forEach { hit ->
                                PreferenceLink(stringResource(hit.label), stringResource(hit.page.title)) { touch.tick(); open(hit.page, hit.id) }
                            }
                            backupTargets.forEach { (id, title) ->
                                PreferenceLink(stringResource(title), data) { touch.tick(); backup(id) }
                            }
                            if (showAbout) PreferenceLink(stringResource(R.string.title_about)) { touch.tick(); about() }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Suggestion(label: Int, action: () -> Unit) {
    val feedback = LocalTouch.current
    TextButton(onClick = { feedback.tick(); action() }, shape = CircleShape,
        modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        colors = ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant)) {
        Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PreferenceAnchor(id: String, selected: String?, container: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Transparent,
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
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else container) {
        Column(Modifier.padding(horizontal = if (highlighted) 12.dp else 0.dp), content = body)
    }
}

@Composable
internal fun SettingsScreen(settings: AppSettings, onBack: () -> Unit, onAbout: () -> Unit, onBackup: (String?) -> Unit,
                   onReorder: () -> Unit, startPage: SettingsPage = SettingsPage.INDEX,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val available = BiometricAuthenticator.available(context)
    var page by rememberSaveable { mutableStateOf(startPage) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    fun closeSearch() { keyboard?.hide(); searching = false }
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
        SettingsSearch(settings, ::closeSearch,
            open = { destination, target -> closeSearch(); selected = target; page = destination },
            backup = { closeSearch(); onBackup(it) }, about = { closeSearch(); onAbout() })
        return
    }
    key(page) {
        SettingsLayout(page, ::navigateUp, { searching = true }) {
                    when (page) {
                        SettingsPage.INDEX -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingsIndex({ onBackup(null) }, { page = it }, onAbout)
                        }
                        SettingsPage.FAQ -> OfflineGuide()
                        SettingsPage.HELP -> SupportIndex { selected = null; page = SettingsPage.FAQ }
                        SettingsPage.UPDATES -> {
                            UpdatePromptTarget(checkOnResume = false)
                            val updates = LocalUpdates.current
                            val checking = updates.status == CheckStatus.CHECKING
                            PreferenceGroup(stringResource(if (updates.play) R.string.play_channel else R.string.github_channel),
                                stringResource(if (updates.play) R.string.play_explanation else R.string.github_explanation)) {
                                Toggle(stringResource(R.string.auto_checks), updates.automatic, true, updates::setAutomaticChecks)
                                PreferenceDivider()
                                PreferenceLink(stringResource(R.string.check_now), enabled = !checking) { updates.check(manual = true) }
                            }
                            when (updates.status) {
                                CheckStatus.CHECKING -> LinearProgressIndicator(Modifier.fillMaxWidth())
                                CheckStatus.CURRENT -> Text(stringResource(R.string.update_current))
                                CheckStatus.FAILED -> Text(stringResource(R.string.update_failed), color = MaterialTheme.colorScheme.error)
                                CheckStatus.AVAILABLE -> Text(stringResource(R.string.update_available))
                                else -> Unit
                            }
                            TextButton({ context.openPublicPage(if (updates.play) PlayListing else ReleasePage, updates.play) }) {
                                Text(stringResource(if (updates.play) R.string.open_play else R.string.open_release))
                            }
                        }
                        SettingsPage.APPEARANCE -> {
                            PreferenceGroup(stringResource(R.string.theme_group)) {
                                PreferenceAnchor("theme", selected) {
                                    ThemePreference(settings.theme, !busy, viewModel::theme)
                                }
                                if (android.os.Build.VERSION.SDK_INT >= 31 && settings.theme == AppTheme.SYSTEM) {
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
                        SettingsPage.GENERAL -> {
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
                                PreferenceAnchor("focus", selected) { Toggle(stringResource(R.string.focus_search), settings.focusSearch, !busy, viewModel::focusSearch) }
                                PreferenceDivider()
                                PreferenceAnchor("minimize", selected) { Toggle(stringResource(R.string.minimize_copy), settings.minimizeOnCopy, !busy, viewModel::minimizeCopy) }
                                PreferenceDivider()
                                PreferenceAnchor("touch", selected) { Toggle(stringResource(R.string.touch_feedback), settings.touchFeedback, !busy, viewModel::touchFeedback,
                                    summary = stringResource(R.string.touch_hint)) }
                                PreferenceDivider()
                                PreferenceAnchor("haptics", selected) { Toggle(stringResource(R.string.setting_haptics), settings.copyHaptics, !busy, viewModel::copyHaptics) }
                                PreferenceDivider()
                                PreferenceLink(stringResource(R.string.setting_shortcuts)) { selected = null; page = SettingsPage.SHORTCUTS }
                            }
                        }
                        SettingsPage.SHORTCUTS -> {
                            PreferenceGroup(stringResource(R.string.tiles_group), stringResource(R.string.tiles_hint)) {
                                ListItem(headlineContent = { Text(stringResource(R.string.tile_add)) }, supportingContent = { Text(stringResource(R.string.tile_add_hint)) },
                                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
                                PreferenceDivider()
                                ListItem(headlineContent = { Text(stringResource(R.string.scan_qr)) }, supportingContent = { Text(stringResource(R.string.tile_scan_hint)) },
                                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
                            }
                        }
                        SettingsPage.SECURITY -> {
                            PreferenceGroup(stringResource(R.string.lock_group), stringResource(R.string.lock_hint)) {
                                PreferenceAnchor("lock", selected) {
                                    PreferenceChoice(stringResource(R.string.setting_method), settings.lockMethod,
                                        listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD,
                                        { it.label }, !busy, ::choose)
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
                    }
                    if (busy) LinearProgressIndicator()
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
private fun Toggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit, summary: String? = null) {
    val feedback = LocalTouch.current
    val supporting: (@Composable () -> Unit)? = if (summary == null) null else { { Text(summary) } }
    ListItem(headlineContent = { Text(label) },
        modifier = Modifier.toggleable(checked, enabled, Role.Switch) { feedback.tick(); change(it) },
        supportingContent = supporting,
        trailingContent = { Switch(checked, onCheckedChange = null, enabled = enabled) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
}
