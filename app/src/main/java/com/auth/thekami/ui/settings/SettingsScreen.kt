package com.auth.thekami.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.auth.thekami.settings.AutoLockDuration
import com.auth.thekami.ui.backup.BackupSection

private data class AboutLink(val label: String, val url: String)

private val ABOUT_LINKS = listOf(
    AboutLink("Website", "https://www.thekami.tech"),
    AboutLink("GitHub", "https://github.com/thekami-dev"),
    AboutLink("LinkedIn", "https://www.linkedin.com/company/thekami"),
    AboutLink("Discord", "https://www.thekami.tech/discord/")
)

private const val THEKAMI_LOGO_URL = "https://www.thekami.tech/logo.png"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateUp: () -> Unit,
    onSignedOut: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val settings by viewModel.settings.collectAsState()
    val isSignedOut by viewModel.isSignedOut.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(isSignedOut) {
        if (isSignedOut) onSignedOut()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(padding)
                .padding(horizontal = 24.dp)
        ) {
            item {
                SettingRow(
                    title = "Allow screenshots",
                    description = "When off, screens showing your codes are hidden from screenshots and recent apps",
                    checked = settings.allowScreenshots,
                    onCheckedChange = viewModel::setAllowScreenshots
                )
            }

            item {
                SettingRow(
                    title = "Biometric app lock",
                    description = "Require fingerprint or face unlock to open KamiAuth",
                    checked = settings.biometricLockEnabled,
                    onCheckedChange = viewModel::setBiometricLockEnabled
                )
            }

            if (settings.biometricLockEnabled) {
                item {
                    Spacer16()
                    Text(
                        text = "Auto-lock after",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer8()
                }
                items(AutoLockDuration.entries) { duration ->
                    AutoLockOptionRow(
                        duration = duration,
                        selected = settings.autoLockDuration == duration,
                        onSelect = { viewModel.setAutoLockDuration(duration) }
                    )
                }
            }

            item {
                Spacer24()
                BackupSection()
                Spacer24()
                HorizontalDivider()
            }

            item {
                Spacer24()
                Text(
                    text = "About",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer8()
            }

            items(ABOUT_LINKS) { link ->
                Text(
                    text = link.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                        }
                        .padding(vertical = 12.dp)
                )
            }

            item {
                Spacer24()
                Button(
                    onClick = viewModel::signOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Sign Out")
                }
            }

            item {
                Spacer24()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Powered by",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(start = 8.dp))
                    AsyncImage(
                        model = THEKAMI_LOGO_URL,
                        contentDescription = "TheKami logo",
                        modifier = Modifier.height(20.dp)
                    )
                }
                Spacer24()
            }
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun AutoLockOptionRow(
    duration: AutoLockDuration,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = duration.label, style = MaterialTheme.typography.bodyLarge)
        if (selected) {
            Text(
                text = "Selected",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun Spacer24() = androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 24.dp))

@Composable
private fun Spacer16() = androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 16.dp))

@Composable
private fun Spacer8() = androidx.compose.foundation.layout.Spacer(modifier = Modifier.padding(top = 8.dp))
