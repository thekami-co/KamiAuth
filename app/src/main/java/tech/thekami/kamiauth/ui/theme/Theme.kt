package tech.thekami.kamiauth.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * KamiAuth is dark-theme only by design. There is no light color scheme
 * and no dynamic color — the pure black / white identity is fixed.
 */
private val KamiAuthColorScheme = darkColorScheme(
    primary = PureWhite,
    onPrimary = PureBlack,
    secondary = PureWhite,
    onSecondary = PureBlack,
    background = PureBlack,
    onBackground = PureWhite,
    surface = SurfaceDark,
    onSurface = PureWhite,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceMuted,
    outline = OutlineDark,
    error = ErrorRed,
    onError = PureBlack
)

@Composable
fun KamiAuthTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KamiAuthColorScheme,
        typography = KamiAuthTypography,
        content = content
    )
}
