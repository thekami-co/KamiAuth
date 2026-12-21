package com.auth.thekami.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(settings: AppSettings, onBack: () -> Unit, onAbout: () -> Unit, onBackup: () -> Unit,
                   viewModel: SettingsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    val available = BiometricAuthenticator.available(context)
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

    Scaffold(topBar = { TopAppBar(title = { Text("Settings") }, navigationIcon = { TextButton(onBack) { Text("Back") } }) }) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Security", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Protect screenshots and previews", Modifier.weight(1f))
                Switch(checked = !settings.allowScreenshots, onCheckedChange = { viewModel.screenshots(!it) }, enabled = !busy)
            }
            Text("Android blocks normal captures and supported recent-app previews. This can't prevent every way of recording the screen.")
            Text("App lock", style = MaterialTheme.typography.titleMedium)
            (listOf(LockMethod.NONE) + available.sortedBy { it.ordinal } + LockMethod.PASSWORD).forEach { method ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(settings.lockMethod == method, { choose(method) }, enabled = !busy && settings.lockMethod != method)
                    Text(method.label)
                }
            }
            if (settings.lockMethod == LockMethod.PASSWORD) OutlinedButton({ choose(LockMethod.PASSWORD) }, enabled = !busy) { Text("Change app password") }
            if (settings.lockMethod != LockMethod.NONE) {
                Text("Lock timing", style = MaterialTheme.typography.titleMedium)
                AutoLockDuration.entries.forEach { duration ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(settings.autoLockDuration == duration, { viewModel.duration(duration) }, enabled = !busy)
                        Text(duration.label)
                    }
                }
            }
            Text("App lock protects the interface. The vault is encrypted separately using Android Keystore.")
            if (busy) LinearProgressIndicator()
            if (error != null) Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
            HorizontalDivider()
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
            AppTheme.entries.forEach { theme -> Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(settings.theme == theme, { viewModel.theme(theme) }, enabled = !busy)
                Text(theme.name.lowercase().replaceFirstChar { it.uppercase() })
            } }
            HorizontalDivider()
            Button(onBackup) { Text("Backup and transfer") }
            TextButton(onAbout) { Text("About KamiAuth") }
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
