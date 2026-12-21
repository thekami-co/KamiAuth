package com.auth.thekami.ui.onboarding

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.Alignment
import com.auth.thekami.ui.components.*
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
    BackHandler(step > 0) { step-- }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
    Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("KamiAuth   /   ${step + 1} of 5", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        LinearProgressIndicator(progress = { (step + 1) / 5f }, modifier = Modifier.fillMaxWidth())
        AnimatedContent(step, label = "Setup step") { page ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (page) {
            0 -> {
                Text("Your sign-in codes, offline", style = MaterialTheme.typography.headlineMedium)
                Text("Generate codes on this device, even in airplane mode. No signup or server is required.")
            }
            1 -> {
                SectionHeading("Add your accounts", "Move your existing codes or start with an empty vault.")
                FilledTonalButton(onBackup, Modifier.fillMaxWidth()) { Text("Import from file") }
                OutlinedButton(onScan, Modifier.fillMaxWidth()) { Text("Scan QR") }
                OutlinedButton(onManual, Modifier.fillMaxWidth()) { Text("Enter manually") }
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
        } }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({ if (step < 4) step++ else viewModel.finishOnboarding(name) }, Modifier.fillMaxWidth(), enabled = !busy) {
            Text(if (step == 4) "Go to home" else if (step in 1..3) "Continue" else "Get started")
        }
        if (step in 1..4) TextButton({ step-- }, enabled = !busy) { Text("Back") }
        if (step != 4) TextButton({ viewModel.finishOnboarding(name) }, enabled = !busy) { Text("Skip setup") }
    }
    }
}
