package com.auth.thekami.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import java.util.Locale

internal val PageGutter = 20.dp
internal val PageWidth = 620.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VaultBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(title = { Text(title, Modifier.semantics { heading() }) }, navigationIcon = {
        if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
    }, actions = actions)
}

@Composable
internal fun SectionHeading(title: String, subtitle: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun ActionRow(title: String, summary: String, icon: ImageVector?, enabled: Boolean = true, action: () -> Unit) {
    Surface(onClick = action, enabled = enabled, modifier = Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        ListItem(headlineContent = { Text(title) }, supportingContent = { Text(summary) },
            leadingContent = { if (icon != null) Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
            trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null) })
    }
}

@Composable
internal fun IssuerIcon(issuer: String?, modifier: Modifier = Modifier) {
    val brand = when (issuer?.trim()?.lowercase(Locale.ROOT)) {
        "github", "github.com" -> R.drawable.ic_brand_github
        "google", "google.com", "accounts.google.com" -> R.drawable.ic_brand_google
        "instagram", "instagram.com" -> R.drawable.ic_brand_instagram
        "microsoft", "microsoft.com", "microsoft account" -> R.drawable.ic_brand_microsoft
        else -> null
    }
    Surface(modifier.size(42.dp), shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
        Box(contentAlignment = Alignment.Center) {
            if (brand != null) Icon(painterResource(brand), null, Modifier.size(23.dp))
            else Icon(Icons.Default.Lock, null, Modifier.size(21.dp))
        }
    }
}
