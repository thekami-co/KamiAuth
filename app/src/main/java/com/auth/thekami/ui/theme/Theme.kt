package com.auth.thekami.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import com.auth.thekami.settings.AppTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Keep the original monochrome dark scheme on systems without dynamic color.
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
fun KamiAuthTheme(theme: AppTheme? = AppTheme.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (theme) {
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) KamiAuthColorScheme else lightColorScheme()
    MaterialTheme(
        colorScheme = scheme,
        typography = KamiAuthTypography,
        content = content
    )
}
