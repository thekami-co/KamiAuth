package com.auth.thekami.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.auth.thekami.settings.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {
    @Test fun namedPalettesMatchTheSpecifiedBaseColors() {
        val expected = mapOf(
            AppTheme.DARK to listOf(0x100A09, 0xC1FF72, 0x211F1D),
            AppTheme.LIGHT to listOf(0xFFFFFF, 0x719F37, 0xF5F5F5),
            AppTheme.TOKYO_NIGHT to listOf(0x1A1B2E, 0xBB9AF7, 0x24283B),
            AppTheme.CAPPADOCIA to listOf(0xE9DCC9, 0xA65D42, 0xF5EBDD),
            AppTheme.MIDNIGHT_OCEAN to listOf(0x101E2B, 0x5EEAD4, 0x1A3040),
        )
        assertEquals(AppTheme.entries.filterNot { it == AppTheme.SYSTEM }, expected.keys.toList())
        expected.forEach { (theme, colors) ->
            val palette = paletteFor(theme)
            assertEquals(colors, listOf(palette.scheme.background, palette.accent, palette.scheme.surface)
                .map { it.toArgb() and 0xFFFFFF })
        }
    }

    @Test fun storedChoicesRoundTripAndSystemUsesBrandPalettes() {
        AppTheme.entries.forEach { assertEquals(it, AppTheme.fromStored(it.name)) }
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStored("unknown"))
        assertEquals(AppTheme.SYSTEM, AppTheme.fromStored(null))
        assertEquals(AppTheme.DARK, AppTheme.SYSTEM.resolve(systemDark = true))
        assertEquals(AppTheme.LIGHT, AppTheme.SYSTEM.resolve(systemDark = false))
    }

    @Test fun textAndOutlinesMeetContrastTargets() {
        for (theme in AppTheme.entries.filterNot { it == AppTheme.SYSTEM }) {
            val c = paletteFor(theme).scheme
            val surfaces = listOf(c.background, c.surface, c.surfaceVariant, c.surfaceBright, c.surfaceDim,
                c.surfaceContainerLowest, c.surfaceContainerLow, c.surfaceContainer, c.surfaceContainerHigh, c.surfaceContainerHighest)
            for (surface in surfaces) {
                listOf(c.onSurface, c.onSurfaceVariant, c.primary, c.error).forEach { contrast(theme, it, surface, 4.5) }
                contrast(theme, c.outline, surface, 3.0)
            }
            listOf(c.onPrimary to c.primary, c.onPrimaryContainer to c.primaryContainer,
                c.onSecondary to c.secondary, c.onSecondaryContainer to c.secondaryContainer,
                c.onTertiary to c.tertiary, c.onTertiaryContainer to c.tertiaryContainer,
                c.onError to c.error, c.onErrorContainer to c.errorContainer,
                c.inverseOnSurface to c.inverseSurface, c.inversePrimary to c.inverseSurface).forEach { (ink, surface) ->
                contrast(theme, ink, surface, 4.5)
            }
        }
    }

    private fun contrast(theme: AppTheme, ink: Color, surface: Color, minimum: Double) {
        val a = ink.luminance().toDouble()
        val b = surface.luminance().toDouble()
        val ratio = (maxOf(a, b) + .05) / (minOf(a, b) + .05)
        assertTrue("$theme: $ink on $surface has ${ratio}:1 contrast (minimum $minimum)", ratio >= minimum)
    }
}
