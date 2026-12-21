package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.fileio.PasswordDialog
import com.auth.thekami.lock.BiometricAuthenticator
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.settings.LockMethod

private enum class Page(val title: String) {
    INDEX("Settings"), APPEARANCE("Appearance"), SECURITY("Security"), ACCOUNTS("Accounts"), SHORTCUTS("Quick Settings")
}

@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit, onAbout: () -> Unit, onBackup: () -> Unit,
                   appearanceOnly: Boolean = false,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val available = BiometricAuthenticator.available(context)
    var page by rememberSaveable { mutableStateOf(if (appearanceOnly) Page.APPEARANCE else Page.INDEX) }
    var search by rememberSaveable { mutableStateOf("") }
    fun navigateUp() { if (page == Page.INDEX || appearanceOnly) onBack() else page = Page.INDEX }
    fun matches(vararg terms: String) = search.trim().split(Regex("\\s+")).all { word -> terms.any { it.contains(word, ignoreCase = true) } }
    BackHandler(page != Page.INDEX) { navigateUp() }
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

    Scaffold(topBar = { VaultBar(page.title, ::navigateUp) }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            AnimatedContent(page, label = "Settings category") { current ->
                Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = if (current == Page.INDEX) 4.dp else PageGutter, vertical = 12.dp)) {
                    when (current) {
                        Page.INDEX -> {
                            OutlinedTextField(search, { search = it.take(128) }, Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                singleLine = true, label = { Text("Search settings") }, leadingIcon = { Icon(Icons.Default.Search, null) },
                                trailingIcon = { if (search.isNotEmpty()) IconButton({ search = "" }) { Icon(Icons.Default.Clear, "Clear search") } })
                            var found = false
                            if (matches("import backup transfer encrypted restore")) {
                                found = true
                                ActionRow("Backup & import", "Import files, move codes or save a backup", Icons.Default.Share, action = onBackup)
                            }
                            if (matches("security privacy lock timeout biometric device credential password screenshot")) {
                                found = true
                                ActionRow("Security & privacy", settings.lockMethod.label, Icons.Default.Lock) { page = Page.SECURITY }
                            }
                            if (matches("appearance theme system light dark dynamic color density identity logo show hide current next code")) {
                                found = true
                                ActionRow("Appearance", "Theme and account cards", Icons.Default.Star) { page = Page.APPEARANCE }
                            }
                            if (matches("accounts sorting default order username display")) {
                                found = true
                                ActionRow("Accounts", settings.sort.label, Icons.Default.AccountCircle) { page = Page.ACCOUNTS }
                            }
                            if (matches("advanced quick settings tile shortcuts scanner")) {
                                found = true
                                ActionRow("Quick Settings", "Add account and scanner shortcuts", Icons.Default.Add) { page = Page.SHORTCUTS }
                            }
                            if (matches("about version licenses privacy open-source notices project links")) {
                                found = true
                                ActionRow("About KamiAuth", "Version, privacy and open-source notices", Icons.Default.Info, action = onAbout)
                            }
                            if (!found) Text("No matching settings", Modifier.padding(16.dp))
                        }
                        Page.APPEARANCE -> {
                            SectionHeading("Color theme", "System follows Android’s light or dark mode.")
                            AppTheme.entries.forEach { theme ->
                                Choice(theme.name.lowercase().replaceFirstChar { it.uppercase() }, settings.theme == theme, !busy) { viewModel.theme(theme) }
                            }
                            if (android.os.Build.VERSION.SDK_INT >= 31) Toggle("Use wallpaper colors", settings.dynamicColor, !busy, viewModel::dynamicColor)
                            HorizontalDivider()
                            SectionHeading("Identity on account cards")
                            AccountIdentity.entries.forEach { identity ->
                                val label = when (identity) {
                                    AccountIdentity.LOGO -> "Logo"
                                    AccountIdentity.NAME -> "Name"
                                    AccountIdentity.LOGO_AND_NAME -> "Logo and name"
                                }
                                Choice(label, settings.accountAppearance.identity == identity, !busy) { viewModel.identity(identity) }
                            }
                            SectionHeading("Card spacing")
                            AccountDensity.entries.forEach { value ->
                                Choice(if (value == AccountDensity.COMPACT) "Compact" else "Comfortable", settings.accountAppearance.density == value, !busy) { viewModel.density(value) }
                            }
                            Toggle("Show current OTP", settings.accountAppearance.showCurrent, !busy, viewModel::showCurrent)
                            Toggle("Show next time-based OTP", settings.accountAppearance.showNext, !busy, viewModel::showNext)
                            Text("Tapping a card still copies the current code when it is hidden.", style = MaterialTheme.typography.bodyMedium)
                        }
                        Page.ACCOUNTS -> {
                            SectionHeading("Default sorting", "Choose Manual order to use the positions you set in account details.")
                            AccountSort.entries.forEach { item -> Choice(item.label, settings.sort == item, !busy) { viewModel.sort(item) } }
                            HorizontalDivider()
                            Toggle("Show usernames below issuers", settings.showUsername, !busy, viewModel::showUsername)
                            Text("Accounts without an issuer still show their name. Search always includes usernames and email addresses.", style = MaterialTheme.typography.bodyMedium)
                        }
                        Page.SHORTCUTS -> {
                            SectionHeading("Add shortcuts to Android", "Swipe down twice, tap Edit, then add either KamiAuth tile to your active Quick Settings.")
                            ListItem(headlineContent = { Text("Add New Account") }, supportingContent = { Text("Opens manual entry after unlock.") })
                            ListItem(headlineContent = { Text("Scan QR") }, supportingContent = { Text("Opens the scanner. The camera starts only when you ask.") })
                        }
                        Page.SECURITY -> {
                            SectionHeading("App lock", "Choose how to open KamiAuth. Android Keystore protects saved accounts independently.")
                            (listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD).forEach { method ->
                                Choice(method.label, settings.lockMethod == method, !busy) { if (settings.lockMethod != method) choose(method) }
                            }
                            if (settings.lockMethod == LockMethod.PASSWORD) OutlinedButton({ choose(LockMethod.PASSWORD) }, enabled = !busy) { Text("Change app password") }
                            if (settings.lockMethod != LockMethod.NONE) {
                                HorizontalDivider()
                                SectionHeading("Lock after leaving")
                                AutoLockDuration.entries.forEach { duration -> Choice(duration.label, settings.autoLockDuration == duration, !busy) { viewModel.duration(duration) } }
                            }
                            HorizontalDivider()
                            Toggle("Protect screenshots and previews", !settings.allowScreenshots, !busy) { viewModel.screenshots(!it) }
                            Text("Blocks normal screenshots and supported recent-app previews. Some capture methods cannot be blocked.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (busy) LinearProgressIndicator()
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            }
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
