package com.auth.thekami.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import com.auth.thekami.settings.AppTheme
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Coordinated high-contrast palettes for explicitly selected themes and older Android versions. */
private val VaultDark = darkColorScheme(
    primary = Color(0xFFADC6FF), onPrimary = Color(0xFF092F62),
    primaryContainer = Color(0xFF204677), onPrimaryContainer = Color(0xFFD7E3FF),
    secondaryContainer = Color(0xFF33445D), onSecondaryContainer = Color(0xFFD9E4F7),
    background = Color(0xFF121820), surface = Color(0xFF121820), surfaceContainer = Color(0xFF202831),
    onSurface = Color(0xFFE2E8F1), onSurfaceVariant = Color(0xFFBBC6D5), outlineVariant = Color(0xFF414C5C)
)

private val VaultLight = lightColorScheme(
    primary = Color(0xFF315A91), onPrimary = Color.White,
    primaryContainer = Color(0xFFD7E3FF), onPrimaryContainer = Color(0xFF152F51),
    secondaryContainer = Color(0xFFDEE8F6), onSecondaryContainer = Color(0xFF25384F),
    background = Color(0xFFF8FAFF), surface = Color(0xFFF8FAFF), surfaceContainer = Color(0xFFEDF2FA),
    onSurface = Color(0xFF192434), onSurfaceVariant = Color(0xFF42536A), outlineVariant = Color(0xFFC4CFDE)
)

@Composable
fun KamiAuthTheme(theme: AppTheme? = AppTheme.SYSTEM, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val dark = when (theme) {
        AppTheme.DARK -> true
        AppTheme.LIGHT -> false
        else -> isSystemInDarkTheme()
    }
    val context = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31 && dynamicColor) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else if (dark) VaultDark else VaultLight
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = KamiAuthTypography,
        shapes = Shapes(small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(12.dp), large = RoundedCornerShape(18.dp)),
        content = content
    )
}
