package com.auth.thekami.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.auth.thekami.R
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.ui.components.PreferenceLink
import com.auth.thekami.ui.components.VaultSheet
import com.auth.thekami.ui.theme.ThemePalette
import com.auth.thekami.ui.theme.paletteFor

@Composable
internal fun ThemePreference(selected: AppTheme, enabled: Boolean, onSelect: (AppTheme) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    PreferenceLink(stringResource(R.string.setting_theme), selected.label, enabled) { open = true }
    if (open) VaultSheet(stringResource(R.string.setting_theme), { open = false }) {
        ThemeSelector(selected, enabled) { next ->
            if (next != selected) onSelect(next)
            open = false
        }
    }
}

@Composable
private fun ThemeSelector(selected: AppTheme, enabled: Boolean, onSelect: (AppTheme) -> Unit) {
    val systemDark = isSystemInDarkTheme()
    Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppTheme.entries.forEach { option ->
            val checked = option == selected
            val shape = MaterialTheme.shapes.medium
            Surface(
                modifier = Modifier.fillMaxWidth().clip(shape).selectable(checked, enabled, Role.RadioButton) { onSelect(option) },
                shape = shape,
                color = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
            ) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (option != AppTheme.SYSTEM) ThemeSwatch(paletteFor(option))
                    Column(Modifier.weight(1f)) {
                        Text(option.label, style = MaterialTheme.typography.titleSmall)
                        val description = when (option) {
                            AppTheme.DARK, AppTheme.LIGHT -> "TheKami signature palette"
                            AppTheme.SYSTEM -> "Currently follows Android’s ${if (systemDark) "dark" else "light"} mode"
                            else -> null
                        }
                        if (description != null) Text(description, style = MaterialTheme.typography.bodySmall)
                    }
                    RadioButton(selected = checked, onClick = null, enabled = enabled)
                }
            }
        }
    }
}

@Composable
private fun ThemeSwatch(palette: ThemePalette) {
    val shape = MaterialTheme.shapes.small
    Box(
        Modifier.size(width = 60.dp, height = 42.dp)
            .clearAndSetSemantics { }
            .clip(shape)
            .background(palette.scheme.background)
            .border(1.dp, palette.scheme.outline, shape)
            .padding(7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clip(MaterialTheme.shapes.extraSmall).background(palette.scheme.surface)) {
            Box(Modifier.align(Alignment.Center).size(width = 25.dp, height = 6.dp)
                .clip(MaterialTheme.shapes.extraSmall).background(palette.accent))
        }
    }
}
