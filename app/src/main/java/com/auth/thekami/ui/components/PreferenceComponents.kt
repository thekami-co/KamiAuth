package com.auth.thekami.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.auth.thekami.R

@Composable
internal fun PreferenceCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(content = content)
    }
}

@Composable
internal fun PreferenceGroup(title: String, description: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, Modifier.padding(start = 8.dp).semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        PreferenceCard(content)
        if (description != null) Text(description, Modifier.padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun PreferenceDivider() = HorizontalDivider(Modifier.padding(horizontal = 16.dp),
    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))

@Composable
internal fun PreferenceLink(title: String, summary: String? = null, enabled: Boolean = true,
                            icon: (@Composable () -> Unit)? = null, onOpen: () -> Unit) {
    val feedback = LocalTouch.current
    PreferenceRow(title, summary, Modifier.clickable(enabled = enabled, role = Role.Button) { feedback.tick(); onOpen() },
        enabled = enabled, icon = if (icon == null) null else ({ Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) { icon() } }),
        trailing = { Icon(painterResource(R.drawable.ic_chevron_right), null, Modifier.size(20.dp)) })
}

@Composable
internal fun PreferenceRow(title: String, summary: String? = null, modifier: Modifier = Modifier,
                           enabled: Boolean = true, icon: (@Composable () -> Unit)? = null,
                           trailing: (@Composable () -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    ListItem(headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        modifier = modifier.fillMaxWidth().heightIn(min = 60.dp),
        supportingContent = if (summary == null) null else ({ Text(summary, style = MaterialTheme.typography.bodySmall) }),
        leadingContent = icon,
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent, leadingIconColor = colors.onSurfaceVariant,
            trailingIconColor = colors.onSurfaceVariant, headlineColor = colors.onSurface.copy(alpha = if (enabled) 1f else .55f)))
}

@Composable
internal fun Toggle(label: String, checked: Boolean, enabled: Boolean, change: (Boolean) -> Unit, summary: String? = null) {
    val touch = LocalTouch.current
    PreferenceRow(label, summary, modifier = Modifier.toggleable(
        value = checked, interactionSource = null, indication = null, enabled = enabled, role = Role.Switch
    ) {
        touch.tick()
        change(it)
    }, enabled = enabled, trailing = {
        val progress by animateFloatAsState(if (checked) 1f else 0f, tween(180), label = "Switch colors")
        val palette = SwitchDefaults.colors()
        val thumb = lerp(palette.uncheckedThumbColor, palette.checkedThumbColor, progress)
        val track = lerp(palette.uncheckedTrackColor, palette.checkedTrackColor, progress)
        val border = lerp(palette.uncheckedBorderColor, palette.checkedBorderColor, progress)
        Switch(checked, onCheckedChange = null, enabled = enabled, colors = palette.copy(
            checkedThumbColor = thumb, uncheckedThumbColor = thumb,
            checkedTrackColor = track, uncheckedTrackColor = track,
            checkedBorderColor = border, uncheckedBorderColor = border
        ))
    })
}

@Composable
internal fun IndexRow(label: Int, action: () -> Unit, icon: @Composable () -> Unit) {
    PreferenceCard { PreferenceLink(stringResource(label), icon = icon, onOpen = action) }
}

@Composable
internal fun <T> PreferenceChoice(title: String, value: T, options: List<T>, label: (T) -> String,
                                  enabled: Boolean, onSelect: (T) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PreferenceLink(title, label(value), enabled) { open = true }
    if (open) VaultSheet(title, { open = false }) {
        PreferenceOptions(value, options, { label(it) }, enabled) { option ->
            open = false
            if (option != value) onSelect(option)
        }
    }
}

@Composable
internal fun <T> PreferenceOptions(value: T, options: List<T>, label: @Composable (T) -> String,
                                   enabled: Boolean, onSelect: (T) -> Unit) {
    val feedback = LocalTouch.current
    PreferenceCard {
        Column(Modifier.selectableGroup()) {
            options.forEachIndexed { index, option ->
                if (index > 0) PreferenceDivider()
                val title = label(option)
                val selected = option == value
                PreferenceRow(title, modifier = Modifier.selectable(selected, enabled, Role.RadioButton) {
                    feedback.tick()
                    onSelect(option)
                }, enabled = enabled, trailing = {
                    RadioButton(selected, onClick = null, enabled = enabled)
                })
            }
        }
    }
}
