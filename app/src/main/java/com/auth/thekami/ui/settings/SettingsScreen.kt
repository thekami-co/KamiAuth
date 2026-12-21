package com.auth.thekami.ui.settings

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import com.auth.thekami.settings.AccountSort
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
import androidx.compose.ui.res.painterResource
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
import com.auth.thekami.ui.about.SupportKoriUrl

internal enum class SettingsPage(val title: String) {
    INDEX("Settings"), APPEARANCE("Appearance"), SECURITY("Security"), ACCOUNTS("General"), SHORTCUTS("Quick Settings")
}

private data class PreferenceTarget(val id: String, val label: String, val page: SettingsPage, val keywords: String)
private val preferenceTargets = listOf(
    PreferenceTarget("lock", "App lock method", SettingsPage.SECURITY, "biometric fingerprint face unlock password device credential pin"),
    PreferenceTarget("relock", "Automatic lock", SettingsPage.SECURITY, "timeout background immediate seconds"),
    PreferenceTarget("capture", "Screenshot protection", SettingsPage.SECURITY, "screen capture privacy"),
    PreferenceTarget("recents", "Hide Android Recents preview", SettingsPage.SECURITY, "background recent apps screenshot privacy"),
    PreferenceTarget("theme", "Color theme", SettingsPage.APPEARANCE, "TheKami Dark Light Tokyo Night Cappadocia Midnight Ocean system palette"),
    PreferenceTarget("dynamic", "Wallpaper colors", SettingsPage.APPEARANCE, "dynamic color material you"),
    PreferenceTarget("identity", "Account identity", SettingsPage.APPEARANCE, "issuer logo name"),
    PreferenceTarget("density", "Card spacing", SettingsPage.APPEARANCE, "density compact comfortable spacious"),
    PreferenceTarget("current", "Show current OTP", SettingsPage.APPEARANCE, "visibility hide code"),
    PreferenceTarget("next", "Show next OTP", SettingsPage.APPEARANCE, "visibility preview hide code"),
    PreferenceTarget("sort", "Default sorting", SettingsPage.ACCOUNTS, "issuer frequently recently newest custom order"),
    PreferenceTarget("username", "Show usernames", SettingsPage.ACCOUNTS, "account identifier email"),
    PreferenceTarget("haptics", "Haptic feedback on copy", SettingsPage.ACCOUNTS, "vibrate vibration clipboard touch"),
    PreferenceTarget("shortcuts", "Quick Settings shortcuts", SettingsPage.SHORTCUTS, "tiles scan add")
)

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
                   onSupport: () -> Unit,
                   startPage: SettingsPage = SettingsPage.INDEX,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val available = BiometricAuthenticator.available(context)
    var page by rememberSaveable { mutableStateOf(startPage) }
    var search by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    fun closeSearch() { keyboard?.hide(); searching = false; search = "" }
    fun navigateUp() {
        if (page == SettingsPage.INDEX && searching) closeSearch()
        else if (page == SettingsPage.INDEX || startPage != SettingsPage.INDEX) onBack()
        else if (page == SettingsPage.SHORTCUTS && selected == null) page = SettingsPage.ACCOUNTS
        else { page = SettingsPage.INDEX; selected = null }
    }
    fun matches(terms: String) = search.trim().split(Regex("\\s+")).all { terms.contains(it, ignoreCase = true) }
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

    key(page) {
        VaultPage(page.title, ::navigateUp, Modifier.imePadding(), actions = {
            if (page == SettingsPage.INDEX && !searching) IconButton({ searching = true }) { Icon(Icons.Default.Search, "Search settings") }
        }) {
                    when (page) {
                        SettingsPage.INDEX -> {
                            AnimatedContent(searching, label = "Settings search") { isSearching ->
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (isSearching) {
                                        val focus = remember { FocusRequester() }
                                        OutlinedTextField(search, { search = it.take(128) }, Modifier.fillMaxWidth().focusRequester(focus),
                                            singleLine = true, label = { Text("Search settings") },
                                            trailingIcon = { IconButton({ if (search.isBlank()) closeSearch() else search = "" }) { Icon(Icons.Default.Clear, "Clear or close search") } })
                                        LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
                                        if (search.isBlank()) Text("Search by preference name or keyword.") else {
                                            val results = preferenceTargets.filter { target ->
                                                matches("${target.label} ${target.page.title} ${target.keywords}") &&
                                                    (target.id != "dynamic" || (android.os.Build.VERSION.SDK_INT >= 31 && settings.theme == AppTheme.SYSTEM)) &&
                                                    (target.id != "recents" || android.os.Build.VERSION.SDK_INT >= 33) &&
                                                    (target.id != "relock" || settings.lockMethod != LockMethod.NONE)
                                            }
                                            val backupTargets = listOf("import" to "Import accounts from file", "export" to "Export accounts", "create" to "Create encrypted backup", "restore" to "Restore backup", "trash" to "Recently Deleted", "duplicates" to "Duplicate accounts")
                                                .filter { (_, title) -> matches("data backup $title") }
                                            results.forEach { hit -> ActionRow(hit.label, hit.page.title, null) {
                                                closeSearch(); selected = hit.id; page = hit.page
                                            } }
                                            backupTargets.forEach { (id, title) -> ActionRow(title, "Data & Backup", null) { closeSearch(); onBackup(id) } }
                                            if (results.isEmpty() && backupTargets.isEmpty()) Text("No matching settings")
                                        }
                                    } else {
                                        PreferenceGroup("Preferences") {
                                            PreferenceLink("Data & Backup", "Import, export and recover accounts", icon = { Icon(painterResource(R.drawable.ic_nav_storage), null) }) { onBackup(null) }
                                            PreferenceDivider()
                                            PreferenceLink("Security", "App lock and screenshot protection", icon = { Icon(Icons.Default.Lock, null) }) { page = SettingsPage.SECURITY }
                                            PreferenceDivider()
                                            PreferenceLink("Appearance", "Theme, card spacing and code visibility", icon = { Icon(painterResource(R.drawable.ic_nav_palette), null) }) { page = SettingsPage.APPEARANCE }
                                            PreferenceDivider()
                                            PreferenceLink("General", "Account ordering, labels and shortcuts", icon = { Icon(Icons.Default.Settings, null) }) { page = SettingsPage.ACCOUNTS }
                                        }
                                        PreferenceGroup("Help and information") {
                                            PreferenceLink("Support", "Find help or report an issue", icon = { Icon(painterResource(R.drawable.ic_nav_help), null) }, onOpen = onSupport)
                                            PreferenceDivider()
                                            SupportThisAppRow()
                                            PreferenceDivider()
                                            PreferenceLink("About KamiAuth", "Version and open-source notices", icon = { Icon(Icons.Default.Info, null) }, onOpen = onAbout)
                                        }
                                    }
                                }
                            }
                        }
                        SettingsPage.APPEARANCE -> {
                            PreferenceGroup("Theme") {
                                PreferenceAnchor("theme", selected) {
                                    ThemePreference(settings.theme, !busy, viewModel::theme)
                                }
                                if (android.os.Build.VERSION.SDK_INT >= 31 && settings.theme == AppTheme.SYSTEM) {
                                    PreferenceDivider()
                                    PreferenceAnchor("dynamic", selected) {
                                        Toggle("Use wallpaper colors", settings.dynamicColor, !busy, viewModel::dynamicColor,
                                            summary = "Applies only while following the system theme.")
                                    }
                                }
                            }
                            PreferenceGroup("Account cards") {
                                PreferenceAnchor("identity", selected) {
                                    PreferenceChoice("Account identity", settings.accountAppearance.identity, AccountIdentity.entries,
                                        label = { identity -> when (identity) {
                                            AccountIdentity.LOGO -> "Logo"
                                            AccountIdentity.NAME -> "Name"
                                            AccountIdentity.LOGO_AND_NAME -> "Logo and name"
                                        } }, enabled = !busy, onSelect = viewModel::identity)
                                }
                                PreferenceDivider()
                                PreferenceAnchor("density", selected) {
                                    PreferenceChoice("Card spacing", settings.accountAppearance.density, AccountDensity.entries,
                                        label = { it.name.lowercase().replaceFirstChar { ch -> ch.uppercase() } }, enabled = !busy, onSelect = viewModel::density)
                                }
                            }
                            PreferenceGroup("Code visibility", "A tap still copies the current code when it is hidden.") {
                                PreferenceAnchor("current", selected) { Toggle("Show current OTP", settings.accountAppearance.showCurrent, !busy, viewModel::showCurrent) }
                                PreferenceDivider()
                                PreferenceAnchor("next", selected) { Toggle("Show next time-based OTP", settings.accountAppearance.showNext, !busy, viewModel::showNext) }
                            }
                        }
                        SettingsPage.ACCOUNTS -> {
                            PreferenceGroup("Account list", "Choose Custom to use the order you set in account details.") {
                                PreferenceAnchor("sort", selected) {
                                    PreferenceChoice("Default sorting", settings.sort, AccountSort.entries, { it.label }, !busy, viewModel::sort)
                                }
                                PreferenceDivider()
                                PreferenceAnchor("username", selected) {
                                    Toggle("Show usernames below issuers", settings.showUsername, !busy, viewModel::showUsername,
                                        summary = "Search still matches usernames and email addresses.")
                                }
                            }
                            PreferenceGroup("Interaction") {
                                PreferenceAnchor("haptics", selected) { Toggle("Haptic feedback on copy", settings.copyHaptics, !busy, viewModel::copyHaptics) }
                                PreferenceDivider()
                                PreferenceLink("Quick Settings shortcuts", "Add the scanner and manual-entry tiles") { selected = null; page = SettingsPage.SHORTCUTS }
                            }
                        }
                        SettingsPage.SHORTCUTS -> {
                            PreferenceGroup("Available tiles", "Swipe down twice, tap Edit, then add a KamiAuth tile to your active Quick Settings.") {
                                ListItem(headlineContent = { Text("Add New Account") }, supportingContent = { Text("Opens manual entry after unlock.") },
                                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
                                PreferenceDivider()
                                ListItem(headlineContent = { Text("Scan QR") }, supportingContent = { Text("Opens the scanner. The camera starts only when you ask.") },
                                    colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
                            }
                        }
                        SettingsPage.SECURITY -> {
                            PreferenceGroup("App lock", "Android Keystore protects saved accounts independently of app lock.") {
                                PreferenceAnchor("lock", selected) {
                                    PreferenceChoice("Unlock method", settings.lockMethod,
                                        listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD,
                                        { it.label }, !busy, ::choose)
                                }
                                if (settings.lockMethod != LockMethod.NONE) {
                                    PreferenceDivider()
                                    PreferenceAnchor("relock", selected) {
                                        PreferenceChoice("Lock after leaving", settings.autoLockDuration, AutoLockDuration.entries,
                                            { it.label }, !busy, viewModel::duration)
                                    }
                                }
                                if (settings.lockMethod == LockMethod.PASSWORD) {
                                    PreferenceDivider()
                                    PreferenceLink("Change app password", enabled = !busy) { choose(LockMethod.PASSWORD) }
                                }
                            }
                            PreferenceGroup("Screen privacy") {
                                PreferenceAnchor("capture", selected) {
                                    Toggle("Screenshot protection", !settings.allowScreenshots, !busy, { viewModel.screenshots(!it) },
                                        summary = "Blocks supported captures and hides recent-app previews.")
                                }
                                if (android.os.Build.VERSION.SDK_INT >= 33) {
                                    PreferenceDivider()
                                    PreferenceAnchor("recents", selected) {
                                        Toggle("Hide Android Recents preview", settings.hideRecents || !settings.allowScreenshots,
                                            !busy && settings.allowScreenshots, viewModel::recents,
                                            summary = if (!settings.allowScreenshots) "Already hidden by screenshot protection." else null)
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
        if (needsCurrentPassword) PasswordDialog("Confirm current app password", false, ::clear) { entered ->
            if (method == LockMethod.PASSWORD) { currentPassword = entered; needsCurrentPassword = false }
            else { viewModel.lock(settings.passwordVerifier ?: "", entered, method); clear() }
        } else if (method == LockMethod.PASSWORD) PasswordDialog("Set app password", true, ::clear) { password ->
            viewModel.lock(settings.passwordVerifier, currentPassword, LockMethod.PASSWORD, password)
            clear()
        }
    }
}

@Composable
private fun SupportThisAppRow() {
    val context = LocalContext.current
    PreferenceLink(stringResource(R.string.support_this_app), stringResource(R.string.support_this_app_description),
        icon = { Icon(painterResource(R.drawable.ic_support_coffee), contentDescription = null) }) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(SupportKoriUrl)).addCategory(Intent.CATEGORY_BROWSABLE))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.support_browser_unavailable, Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit, summary: String? = null) {
    val supporting: (@Composable () -> Unit)? = if (summary == null) null else { { Text(summary) } }
    ListItem(headlineContent = { Text(label) },
        modifier = Modifier.toggleable(checked, enabled, Role.Switch, change),
        supportingContent = supporting,
        trailingContent = { Switch(checked, onCheckedChange = null, enabled = enabled) },
        colors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent))
}
