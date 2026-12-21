package com.auth.thekami.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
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
import android.graphics.Color as AndroidColor

@Composable
@Suppress("DEPRECATION") // Older Android versions still use these colors for edge-to-edge bars.
fun KamiAuthTheme(theme: AppTheme = AppTheme.SYSTEM, dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val palette = paletteFor(theme, isSystemInDarkTheme())
    val context = LocalContext.current
    val scheme = if (Build.VERSION.SDK_INT >= 31 && theme == AppTheme.SYSTEM && dynamicColor) {
        if (palette.isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else palette.scheme
    SideEffect {
        (context as? Activity)?.window?.let { window ->
            window.statusBarColor = AndroidColor.TRANSPARENT
            window.navigationBarColor = AndroidColor.TRANSPARENT
            if (Build.VERSION.SDK_INT >= 29) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, window.decorView).apply {
                isAppearanceLightStatusBars = !palette.isDark
                isAppearanceLightNavigationBars = !palette.isDark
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
