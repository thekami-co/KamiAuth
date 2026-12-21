package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import com.auth.thekami.settings.AccountSort
import com.auth.thekami.settings.AccountDensity
import com.auth.thekami.settings.AccountIdentity
import com.auth.thekami.ui.components.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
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

internal enum class SettingsPage(val title: String) {
    INDEX("Settings"), APPEARANCE("Appearance"), SECURITY("Security"), ACCOUNTS("General"), SHORTCUTS("Quick Settings")
}

private data class PreferenceTarget(val id: String, val label: String, val page: SettingsPage, val keywords: String)
private val preferenceTargets = listOf(
    PreferenceTarget("lock", "App lock method", SettingsPage.SECURITY, "biometric fingerprint face unlock password device credential pin"),
    PreferenceTarget("relock", "Automatic lock", SettingsPage.SECURITY, "timeout background immediate seconds"),
    PreferenceTarget("capture", "Screenshot protection", SettingsPage.SECURITY, "screen capture privacy"),
    PreferenceTarget("recents", "Hide Android Recents preview", SettingsPage.SECURITY, "background recent apps screenshot privacy"),
    PreferenceTarget("theme", "Color theme", SettingsPage.APPEARANCE, "dark light system"),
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
internal fun PreferenceAnchor(id: String, selected: String?, body: @Composable ColumnScope.() -> Unit) {
    val anchor = remember { BringIntoViewRequester() }
    val highlighted = id == selected
    LaunchedEffect(highlighted) {
        if (highlighted) {
            withFrameNanos { }
            anchor.bringIntoView()
        }
    }
    Surface(Modifier.fillMaxWidth().bringIntoViewRequester(anchor), shape = MaterialTheme.shapes.medium,
        color = if (highlighted) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface) {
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
                                                    (target.id != "dynamic" || android.os.Build.VERSION.SDK_INT >= 31) &&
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
                                        SettingsCategory("Data & Backup", "Import, export and recover accounts", { Icon(painterResource(R.drawable.ic_nav_storage), null) }) { onBackup(null) }
                                        SettingsCategory("Security", "App lock and screenshot protection", { Icon(Icons.Default.Lock, null) }) { page = SettingsPage.SECURITY }
                                        SettingsCategory("Appearance", "Theme, card spacing and code visibility", { Icon(painterResource(R.drawable.ic_nav_palette), null) }) { page = SettingsPage.APPEARANCE }
                                        SettingsCategory("General", "Account ordering, labels and shortcuts", { Icon(Icons.Default.Settings, null) }) { page = SettingsPage.ACCOUNTS }
                                        SettingsCategory("Support", "Find help or report an issue", { Icon(painterResource(R.drawable.ic_nav_help), null) }, onSupport)
                                        SettingsCategory("About KamiAuth", "Version and open-source notices", { Icon(Icons.Default.Info, null) }, onAbout)
                                    }
                                }
                            }
                        }
                        SettingsPage.APPEARANCE -> {
                            PreferenceAnchor("theme", selected) {
                            SectionHeading("Color theme", "System follows Android’s light or dark mode.")
                            AppTheme.entries.forEach { theme ->
                                Choice(theme.name.lowercase().replaceFirstChar { it.uppercase() }, settings.theme == theme, !busy) { viewModel.theme(theme) }
                            }
                            }
                            if (android.os.Build.VERSION.SDK_INT >= 31) PreferenceAnchor("dynamic", selected) {
                                Toggle("Use wallpaper colors", settings.dynamicColor, !busy, viewModel::dynamicColor)
                            }
                            HorizontalDivider()
                            PreferenceAnchor("identity", selected) {
                            SectionHeading("Identity on account cards")
                            AccountIdentity.entries.forEach { identity ->
                                val label = when (identity) {
                                    AccountIdentity.LOGO -> "Logo"
                                    AccountIdentity.NAME -> "Name"
                                    AccountIdentity.LOGO_AND_NAME -> "Logo and name"
                                }
                                Choice(label, settings.accountAppearance.identity == identity, !busy) { viewModel.identity(identity) }
                            }
                            }
                            PreferenceAnchor("density", selected) {
                            SectionHeading("Card spacing")
                            AccountDensity.entries.forEach { value ->
                                Choice(value.name.lowercase().replaceFirstChar { it.uppercase() }, settings.accountAppearance.density == value, !busy) { viewModel.density(value) }
                            }
                            }
                            PreferenceAnchor("current", selected) { Toggle("Show current OTP", settings.accountAppearance.showCurrent, !busy, viewModel::showCurrent) }
                            PreferenceAnchor("next", selected) { Toggle("Show next time-based OTP", settings.accountAppearance.showNext, !busy, viewModel::showNext) }
                            Text("Tapping a card still copies the current code when it is hidden.", style = MaterialTheme.typography.bodyMedium)
                        }
                        SettingsPage.ACCOUNTS -> {
                            PreferenceAnchor("sort", selected) {
                            SectionHeading("Default sorting", "Choose Custom to use the order you set in account details.")
                            AccountSort.entries.forEach { item -> Choice(item.label, settings.sort == item, !busy) { viewModel.sort(item) } }
                            }
                            HorizontalDivider()
                            PreferenceAnchor("username", selected) { Toggle("Show usernames below issuers", settings.showUsername, !busy, viewModel::showUsername) }
                            Text("Accounts without an issuer still show their name. Search always includes usernames and email addresses.", style = MaterialTheme.typography.bodyMedium)
                            PreferenceAnchor("haptics", selected) { Toggle("Haptic feedback on copy", settings.copyHaptics, !busy, viewModel::copyHaptics) }
                            ActionRow("Quick Settings shortcuts", "Add the scanner and manual-entry tiles", Icons.Default.Add) { selected = null; page = SettingsPage.SHORTCUTS }
                        }
                        SettingsPage.SHORTCUTS -> {
                            SectionHeading("Add shortcuts to Android", "Swipe down twice, tap Edit, then add either KamiAuth tile to your active Quick Settings.")
                            ListItem(headlineContent = { Text("Add New Account") }, supportingContent = { Text("Opens manual entry after unlock.") })
                            ListItem(headlineContent = { Text("Scan QR") }, supportingContent = { Text("Opens the scanner. The camera starts only when you ask.") })
                        }
                        SettingsPage.SECURITY -> {
                            PreferenceAnchor("lock", selected) {
                            SectionHeading("App lock", "Choose how to open KamiAuth. Android Keystore protects saved accounts independently.")
                            (listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD).forEach { method ->
                                Choice(method.label, settings.lockMethod == method, !busy) { if (settings.lockMethod != method) choose(method) }
                            }
                            if (settings.lockMethod == LockMethod.PASSWORD) OutlinedButton({ choose(LockMethod.PASSWORD) }, enabled = !busy) { Text("Change app password") }
                            }
                            if (settings.lockMethod != LockMethod.NONE) {
                                HorizontalDivider()
                                PreferenceAnchor("relock", selected) {
                                    SectionHeading("Lock after leaving")
                                    AutoLockDuration.entries.forEach { duration -> Choice(duration.label, settings.autoLockDuration == duration, !busy) { viewModel.duration(duration) } }
                                }
                            }
                            HorizontalDivider()
                            PreferenceAnchor("capture", selected) { Toggle("Screenshot protection", !settings.allowScreenshots, !busy) { viewModel.screenshots(!it) } }
                            if (android.os.Build.VERSION.SDK_INT >= 33) PreferenceAnchor("recents", selected) {
                                Toggle("Hide Android Recents preview", settings.hideRecents || !settings.allowScreenshots,
                                    !busy && settings.allowScreenshots, viewModel::recents)
                            }
                            Text("Screenshot protection also hides supported recent-app previews. Some capture methods cannot be blocked.", style = MaterialTheme.typography.bodyMedium)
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
private fun SettingsCategory(title: String, description: String, icon: @Composable () -> Unit, onOpen: () -> Unit) {
    Surface(onClick = onOpen, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) { icon() }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().selectable(selected, enabled, Role.RadioButton, onClick).heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RadioButton(selected, onClick = null, enabled = enabled)
        Text(label)
    }
}

@Composable
private fun Toggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked, enabled, Role.Switch, change).heightIn(min = 64.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f))
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}
