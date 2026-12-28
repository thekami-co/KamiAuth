package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.settings.AppSettings
import com.auth.thekami.settings.LockMethod
import com.auth.thekami.ui.components.*

private data class PreferenceTarget(val id: String, val label: Int, val page: SettingsPage, val keywords: String)
private val preferenceTargets = listOf(
    PreferenceTarget("lock", R.string.setting_method, SettingsPage.SECURITY, "app lock biometric fingerprint face password device credential pin"),
    PreferenceTarget("password", R.string.setting_password, SettingsPage.SECURITY, "update password"),
    PreferenceTarget("relock", R.string.setting_duration, SettingsPage.SECURITY, "automatic timeout background immediate seconds"),
    PreferenceTarget("capture", R.string.setting_capture, SettingsPage.SECURITY, "screen capture privacy"),
    PreferenceTarget("recents", R.string.setting_recents, SettingsPage.SECURITY, "background recent apps screenshot privacy"),
    PreferenceTarget("theme", R.string.setting_theme, SettingsPage.APPEARANCE, "device dark light system appearance"),
    PreferenceTarget("onlineLogos", R.string.online_logos, SettingsPage.APPEARANCE, "logo domain website icon download favicon"),
    PreferenceTarget("trashButton", R.string.show_trash_button, SettingsPage.GENERAL, "home floating trash shortcut"),
    PreferenceTarget("help", R.string.support_group, SettingsPage.HELP, "offline help guide how to use KamiAuth blog troubleshooting instructions report bug suggest feature donate donation supportkori support thekami development contribute"),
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
internal fun SettingsSearch(settings: AppSettings, close: () -> Unit, open: (SettingsPage, String?) -> Unit,
                           backup: (String?) -> Unit, about: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val scroll = key(query) { rememberScrollState() }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        if (query.isEmpty()) { focus.requestFocus(); keyboard?.show() }
    }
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
                            (target.id != "dynamic" || android.os.Build.VERSION.SDK_INT >= 31) &&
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
                    val showAbout = matches("${stringResource(R.string.title_about)} ${stringResource(R.string.privacy_policy)} ${stringResource(R.string.terms_of_service)} ${stringResource(R.string.github_title)} GitHub source available licenses credits")
                    if (!showAbout && results.isEmpty() && backupTargets.isEmpty()) {
                        Text(stringResource(R.string.no_settings), color = colors.onSurfaceVariant)
                    } else PreferenceCard {
                        results.forEach { hit ->
                            PreferenceLink(stringResource(hit.label), stringResource(hit.page.title)) { open(hit.page, hit.id) }
                        }
                        backupTargets.forEach { (id, title) ->
                            PreferenceLink(stringResource(title), data) { backup(id) }
                        }
                        if (showAbout) PreferenceLink(stringResource(R.string.title_about), onOpen = about)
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
