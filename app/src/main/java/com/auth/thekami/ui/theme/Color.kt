package com.auth.thekami.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.auth.thekami.settings.AppTheme

internal data class ThemePalette(val accent: Color, val scheme: ColorScheme, val isDark: Boolean)

private val palettes = mapOf(
    AppTheme.DARK to palette(true, 0x100A09, 0xC1FF72, 0x211F1D, 0xC1FF72, 0xF5EDE8, 0xC9C0B8, 0x928A82),
    AppTheme.LIGHT to palette(false, 0xFFFFFF, 0x719F37, 0xF5F5F5, 0x42651A, 0x20251D, 0x4E5848, 0x687361),
    AppTheme.TOKYO_NIGHT to palette(true, 0x1A1B2E, 0xBB9AF7, 0x24283B, 0xBB9AF7, 0xF0ECFA, 0xCBC3DB, 0x9D91B3),
    AppTheme.CAPPADOCIA to palette(false, 0xE9DCC9, 0xA65D42, 0xF5EBDD, 0x783A27, 0x322319, 0x594337, 0x836755),
    AppTheme.MIDNIGHT_OCEAN to palette(true, 0x101E2B, 0x5EEAD4, 0x1A3040, 0x5EEAD4, 0xEAF8FA, 0xB8D1D8, 0x82A5AF),
)

internal fun paletteFor(theme: AppTheme, systemDark: Boolean = false): ThemePalette =
    palettes.getValue(theme.resolve(systemDark))

private fun rgb(value: Int) = Color(value or 0xFF000000.toInt())

/** Mixes two opaque colors into a single flat, opaque surface color. */
private fun mix(base: Color, tint: Color, fraction: Float) = Color(
    base.red + (tint.red - base.red) * fraction,
    base.green + (tint.green - base.green) * fraction,
    base.blue + (tint.blue - base.blue) * fraction,
)

private fun palette(dark: Boolean, background: Int, accent: Int, surface: Int,
                    readableAccent: Int, text: Int, muted: Int, outline: Int): ThemePalette {
    val base = rgb(background)
    val card = rgb(surface)
    val brand = rgb(accent)
    val primary = rgb(readableAccent)
    val ink = rgb(text)
    val subdued = rgb(muted)
    val border = rgb(outline)
    val inverse = if (dark) rgb(0xF5F1E8) else rgb(0x302820)
    val inverseInk = if (dark) rgb(0x332B27) else rgb(0xFFF3E7)
    val inverseAccent = if (dark) mix(primary, Color.Black, .64f) else mix(brand, Color.White, .60f)
    val primaryFill = if (dark) mix(card, brand, .23f) else mix(brand, Color.White, .12f)
    val secondaryFill = mix(card, brand, if (dark) .14f else .24f)
    val neutralVariant = mix(card, ink, if (dark) .10f else .06f)
    val error = rgb(if (dark) 0xFFB4AB else 0x8B241B)
    val errorFill = rgb(if (dark) 0x681E1B else 0xFFDBD5)
    val baseScheme = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = baseScheme.copy(
        primary = primary, onPrimary = if (dark) base else Color.White,
        primaryContainer = primaryFill, onPrimaryContainer = if (dark) ink else Color.Black,
        secondary = if (dark) subdued else primary,
        onSecondary = if (dark) base else Color.White,
        secondaryContainer = secondaryFill, onSecondaryContainer = ink,
        tertiary = if (dark) brand else primary, onTertiary = if (dark) base else Color.White,
        tertiaryContainer = mix(card, brand, if (dark) .18f else .17f), onTertiaryContainer = ink,
        background = base, onBackground = ink,
        surface = card, onSurface = ink, surfaceVariant = neutralVariant, onSurfaceVariant = subdued,
        surfaceTint = brand, inverseSurface = inverse, inverseOnSurface = inverseInk, inversePrimary = inverseAccent,
        error = error, onError = rgb(if (dark) 0x561712 else 0xFFFFFF),
        errorContainer = errorFill, onErrorContainer = rgb(if (dark) 0xFFDAD4 else 0x3C0A05),
        outline = border, outlineVariant = mix(card, border, .43f), scrim = Color.Black,
        surfaceBright = if (dark) mix(card, ink, .10f) else mix(card, Color.White, .65f),
        surfaceDim = if (dark) base else mix(card, ink, .13f),
        surfaceContainerLowest = if (dark) base else mix(base, Color.White, .38f),
        surfaceContainerLow = mix(base, card, .65f), surfaceContainer = card,
        surfaceContainerHigh = mix(card, ink, if (dark) .08f else .04f),
        surfaceContainerHighest = mix(card, ink, if (dark) .10f else .07f),
    )
    return ThemePalette(brand, scheme, dark)
}
