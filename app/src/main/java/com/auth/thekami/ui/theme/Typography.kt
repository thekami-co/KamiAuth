package com.auth.thekami.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.auth.thekami.R

@OptIn(ExperimentalTextApi::class)
private fun dmSans(weight: FontWeight) = Font(
    resId = R.font.dm_sans,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight))
)

private val DmSans = FontFamily(
    dmSans(FontWeight.Normal),
    dmSans(FontWeight.Medium),
    dmSans(FontWeight.SemiBold),
    dmSans(FontWeight.Bold)
)

internal val KamiAuthTypography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = DmSans),
        displayMedium = displayMedium.copy(fontFamily = DmSans),
        displaySmall = displaySmall.copy(fontFamily = DmSans),
        headlineLarge = headlineLarge.copy(fontFamily = DmSans),
        headlineMedium = headlineMedium.copy(fontFamily = DmSans),
        headlineSmall = headlineSmall.copy(fontFamily = DmSans),
        titleLarge = titleLarge.copy(fontFamily = DmSans),
        titleMedium = titleMedium.copy(fontFamily = DmSans),
        titleSmall = titleSmall.copy(fontFamily = DmSans),
        bodyLarge = bodyLarge.copy(fontFamily = DmSans),
        bodyMedium = bodyMedium.copy(fontFamily = DmSans),
        bodySmall = bodySmall.copy(fontFamily = DmSans),
        labelLarge = labelLarge.copy(fontFamily = DmSans),
        labelMedium = labelMedium.copy(fontFamily = DmSans),
        labelSmall = labelSmall.copy(fontFamily = DmSans)
    )
}
