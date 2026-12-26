package com.auth.thekami.ui.components

import com.auth.thekami.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
internal fun PreferenceGroup(title: String, description: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 4.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary)
        if (description != null) Text(description, Modifier.padding(horizontal = 4.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(content = content)
        }
    }
}

@Composable
internal fun PreferenceDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))

@Composable
internal fun PreferenceLink(title: String, summary: String? = null, enabled: Boolean = true,
                            icon: (@Composable () -> Unit)? = null, onOpen: () -> Unit) {
    val supporting: (@Composable () -> Unit)? = if (summary == null) null else { { Text(summary) } }
    ListItem(
        headlineContent = { Text(title) },
        modifier = Modifier.heightIn(min = 56.dp).clickable(enabled = enabled, onClick = onOpen),
        supportingContent = supporting,
        leadingContent = icon,
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(20.dp)) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent,
            leadingIconColor = MaterialTheme.colorScheme.primary,
            trailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            headlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else .55f)),
    )
}

@Composable
internal fun <T> PreferenceChoice(title: String, value: T, options: List<T>, label: (T) -> String,
                                  enabled: Boolean, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    PreferenceLink(title, label(value), enabled) { open = true }
    if (open) VaultSheet(title, { open = false }) {
        Column(Modifier.fillMaxWidth().selectableGroup()) {
            options.forEach { option ->
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    .selectable(option == value, enabled, Role.RadioButton) {
                        open = false
                        if (option != value) onSelect(option)
                    }.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    RadioButton(selected = option == value, onClick = null, enabled = enabled)
                    Text(label(option), Modifier.weight(1f))
                }
            }
        }
        TextButton({ open = false }, Modifier.align(Alignment.End)) { Text(stringResource(R.string.done_action)) }
    }
}
