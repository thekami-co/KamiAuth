package com.auth.thekami.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.PageWidth
import com.auth.thekami.ui.components.SectionHeading

@Composable
fun OnboardingScreen(onImport: () -> Unit, onScan: () -> Unit,
                     onFinish: () -> Unit, busy: Boolean, error: String?) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    BackHandler(page > 0 && !busy) { page = 0 }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AnimatedContent(page, label = "Setup step") { step ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (step) {
                        0 -> {
                            Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(64.dp))
                            SectionHeading(stringResource(R.string.app_name), stringResource(R.string.welcome_privacy_hint))
                            Text(stringResource(R.string.welcome_backup_hint), style = MaterialTheme.typography.bodyMedium)
                        }
                        else -> {
                            SectionHeading(stringResource(R.string.welcome_accounts), stringResource(R.string.empty_vault_hint))
                            Button(onImport, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.import_accounts)) }
                            OutlinedButton(onScan, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.scan_qr)) }
                        }
                    }
                }
            }
            if (page == 0) Button({ page = 1 }, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.continue_action)) }
            else TextButton(onFinish, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.start_fresh)) }
            if (page > 0) TextButton({ page = 0 }, enabled = !busy) { Text(stringResource(R.string.back_action)) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}
