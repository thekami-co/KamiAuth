package com.auth.thekami.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.auth.thekami.R
import com.auth.thekami.settings.AppTheme
import com.auth.thekami.ui.components.LocalTouch
import com.auth.thekami.ui.components.PreferenceDivider
import com.auth.thekami.ui.components.PreferenceRow
import com.auth.thekami.ui.theme.ThemePalette
import com.auth.thekami.ui.theme.paletteFor

@Composable
internal fun ThemePreference(selected: AppTheme, enabled: Boolean, onSelect: (AppTheme) -> Unit) {
    val feedback = LocalTouch.current
    val systemDark = isSystemInDarkTheme()
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        AppTheme.entries.sortedBy { it != AppTheme.SYSTEM }.forEachIndexed { index, option ->
            if (index > 0) PreferenceDivider()
            val checked = option == selected
            val description = when (option) {
                AppTheme.DARK, AppTheme.LIGHT -> stringResource(R.string.theme_signature)
                AppTheme.SYSTEM -> stringResource(if (systemDark) R.string.theme_system_dark else R.string.theme_system_light)
                else -> null
            }
            PreferenceRow(option.label, description,
                modifier = Modifier.selectable(checked, enabled, Role.RadioButton) {
                    if (!checked) { feedback.tick(); onSelect(option) }
                },
                enabled = enabled,
                icon = { ThemeSwatch(paletteFor(option, systemDark)) },
                trailing = { RadioButton(checked, onClick = null, enabled = enabled) })
        }
    }
}

@Composable
private fun ThemeSwatch(palette: ThemePalette) {
    val shape = MaterialTheme.shapes.small
    Box(
        Modifier.size(width = 44.dp, height = 34.dp)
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
