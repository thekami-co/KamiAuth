package com.auth.thekami.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.auth.thekami.ui.settings.SettingsViewModel

@Composable
fun OnboardingScreen(onManual: () -> Unit, onScan: () -> Unit, onBackup: () -> Unit, onSecurity: () -> Unit,
                     viewModel: SettingsViewModel = hiltViewModel()) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val error by viewModel.error.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("KamiAuth", style = MaterialTheme.typography.headlineMedium)
        LinearProgressIndicator(progress = { (step + 1) / 5f }, modifier = Modifier.fillMaxWidth())
        when (step) {
            0 -> { Text("Welcome", style = MaterialTheme.typography.titleLarge); Text("Generate sign-in codes entirely on this device. No account is required.") }
            1 -> {
                Text("Add your accounts", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(onBackup) { Text("Import from file") }
                OutlinedButton(onScan) { Text("Scan QR") }
                OutlinedButton(onManual) { Text("Enter manually") }
            }
            2 -> {
                Text("Personalize (optional)", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(name, { name = it.take(64) }, label = { Text("Preferred name") }, singleLine = true)
                Text("This stays on your device.")
            }
            3 -> {
                Text("Protect the app (optional)", style = MaterialTheme.typography.titleLarge)
                Text("Choose supported device authentication or an app password. You can do this later in Settings.")
                OutlinedButton(onSecurity) { Text("Open security settings") }
            }
            else -> {
                Text("Plan for recovery", style = MaterialTheme.typography.titleLarge)
                Text("Before switching devices, create and verify an encrypted backup. Keep the password separately; KamiAuth cannot recover it.")
                OutlinedButton(onBackup) { Text("Backup and transfer") }
            }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({ if (step < 4) step++ else viewModel.finishOnboarding(name) }, enabled = !busy) {
            Text(if (step == 4) "Go to home" else if (step in 1..3) "Continue or skip" else "Get started")
        }
        if (step in 1..4) TextButton({ step-- }, enabled = !busy) { Text("Back") }
        if (step != 4) TextButton({ viewModel.finishOnboarding(name) }, enabled = !busy) { Text("Skip setup") }
    }
}
