package com.auth.thekami.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.ui.components.PageWidth
import com.auth.thekami.ui.components.SectionHeading

@Composable
fun OnboardingScreen(name: String, onName: (String) -> Unit, onImport: () -> Unit, onScan: () -> Unit,
                     onFinish: () -> Unit, busy: Boolean, error: String?) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var showIntro by rememberSaveable { mutableStateOf(true) }
    if (showIntro) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BrandIntro { showIntro = false }
            }
        }
        return
    }
    BackHandler(page > 0 && !busy) { page-- }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = PageWidth).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AnimatedContent(page, label = "Setup step") { step ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when (step) {
                        0 -> {
                            SectionHeading(stringResource(R.string.welcome_name), stringResource(R.string.welcome_name_hint))
                            OutlinedTextField(name, { onName(it.take(64)) }, Modifier.fillMaxWidth(),
                                label = { Text(stringResource(R.string.preferred_name)) }, singleLine = true)
                        }
                        1 -> SectionHeading(stringResource(R.string.welcome_privacy), stringResource(R.string.welcome_privacy_hint))
                        2 -> SectionHeading(stringResource(R.string.welcome_backup), stringResource(R.string.welcome_backup_hint))
                        else -> {
                            SectionHeading(stringResource(R.string.welcome_accounts), stringResource(R.string.empty_vault_hint))
                            Button(onImport, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.import_accounts)) }
                            OutlinedButton(onScan, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.scan_qr)) }
                        }
                    }
                }
            }
            if (page < 3) Button({ page++ }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.continue_action)) }
            else TextButton(onFinish, Modifier.fillMaxWidth(), enabled = !busy) { Text(stringResource(R.string.start_fresh)) }
            if (page > 0) TextButton({ page-- }, enabled = !busy) { Text(stringResource(R.string.back_action)) }
            if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun BrandIntro(onFinished: () -> Unit) {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        reveal.animateTo(1f, animationSpec = tween(durationMillis = 380))
        onFinished()
    }
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(78.dp)
            .graphicsLayer { alpha = reveal.value; scaleX = .85f + .15f * reveal.value; scaleY = scaleX })
    }
    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
}
