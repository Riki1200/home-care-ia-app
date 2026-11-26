/*
 *
 *  *
 *  *  * Copyright (c) 2026
 *  *  *
 *  *  * Author: Athar Gul
 *  *  * GitHub: https://github.com/DevAtrii/Kmp-Starter-Template
 *  *  * YouTube: https://www.youtube.com/@devatrii/videos
 *  *  *
 *  *  * All rights reserved.
 *  *
 *  *
 *
 */

package com.homecare.app.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import com.homecare.app.ui_utils.theme.getDynamicColorScheme


val lightScheme =
    lightColorScheme(
        primary = primaryLight,
        onPrimary = onPrimaryLight,
        primaryContainer = primaryContainerLight,
        onPrimaryContainer = onPrimaryContainerLight,
        secondary = secondaryLight,
        onSecondary = onSecondaryLight,
        secondaryContainer = secondaryContainerLight,
        onSecondaryContainer = onSecondaryContainerLight,
        tertiary = tertiaryLight,
        onTertiary = onTertiaryLight,
        tertiaryContainer = tertiaryContainerLight,
        onTertiaryContainer = onTertiaryContainerLight,
        error = errorLight,
        onError = onErrorLight,
        errorContainer = errorContainerLight,
        onErrorContainer = onErrorContainerLight,
        background = backgroundLight,
        onBackground = onBackgroundLight,
        surface = surfaceLight,
        onSurface = onSurfaceLight,
        surfaceVariant = surfaceVariantLight,
        onSurfaceVariant = onSurfaceVariantLight,
        outline = outlineLight,
        outlineVariant = outlineVariantLight,
        scrim = scrimLight,
        inverseSurface = inverseSurfaceLight,
        inverseOnSurface = inverseOnSurfaceLight,
        inversePrimary = inversePrimaryLight,
        surfaceDim = surfaceDimLight,
        surfaceBright = surfaceBrightLight,
        surfaceContainerLowest = surfaceContainerLowestLight,
        surfaceContainerLow = surfaceContainerLowLight,
        surfaceContainer = surfaceContainerLight,
        surfaceContainerHigh = surfaceContainerHighLight,
        surfaceContainerHighest = surfaceContainerHighestLight,
    )

val darkScheme =
    darkColorScheme(
        primary = primaryDark,
        onPrimary = onPrimaryDark,
        primaryContainer = primaryContainerDark,
        onPrimaryContainer = onPrimaryContainerDark,
        secondary = secondaryDark,
        onSecondary = onSecondaryDark,
        secondaryContainer = secondaryContainerDark,
        onSecondaryContainer = onSecondaryContainerDark,
        tertiary = tertiaryDark,
        onTertiary = onTertiaryDark,
        tertiaryContainer = tertiaryContainerDark,
        onTertiaryContainer = onTertiaryContainerDark,
        error = errorDark,
        onError = onErrorDark,
        errorContainer = errorContainerDark,
        onErrorContainer = onErrorContainerDark,
        background = backgroundDark,
        onBackground = onBackgroundDark,
        surface = surfaceDark,
        onSurface = onSurfaceDark,
        surfaceVariant = surfaceVariantDark,
        onSurfaceVariant = onSurfaceVariantDark,
        outline = outlineDark,
        outlineVariant = outlineVariantDark,
        scrim = scrimDark,
        inverseSurface = inverseSurfaceDark,
        inverseOnSurface = inverseOnSurfaceDark,
        inversePrimary = inversePrimaryDark,
        surfaceDim = surfaceDimDark,
        surfaceBright = surfaceBrightDark,
        surfaceContainerLowest = surfaceContainerLowestDark,
        surfaceContainerLow = surfaceContainerLowDark,
        surfaceContainer = surfaceContainerDark,
        surfaceContainerHigh = surfaceContainerHighDark,
        surfaceContainerHighest = surfaceContainerHighestDark,
    )






@Composable
fun ApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Dynamic color is available on Android 12+
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val dynamicColorScheme = getDynamicColorScheme(darkTheme = darkTheme)
    val colorScheme =
        when {
            dynamicColor && dynamicColorScheme != null -> dynamicColorScheme
            darkTheme -> darkScheme
            else -> lightScheme
        }

    // Home Care type scale: Manrope is wide, so sizes are a step tighter than Material defaults.
    val f = getAppFontFamily()
    val appTypography =
        Typography(
            displayLarge = baselineTypography.displayLarge.copy(fontFamily = f, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            displayMedium = baselineTypography.displayMedium.copy(fontFamily = f, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            displaySmall = baselineTypography.displaySmall.copy(fontFamily = f, fontSize = 32.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
            headlineLarge = baselineTypography.headlineLarge.copy(fontFamily = f, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
            headlineMedium = baselineTypography.headlineMedium.copy(fontFamily = f, fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
            headlineSmall = baselineTypography.headlineSmall.copy(fontFamily = f, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp),
            titleLarge = baselineTypography.titleLarge.copy(fontFamily = f, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold),
            titleMedium = baselineTypography.titleMedium.copy(fontFamily = f, fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
            titleSmall = baselineTypography.titleSmall.copy(fontFamily = f, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold),
            bodyLarge = baselineTypography.bodyLarge.copy(fontFamily = f, fontSize = 15.sp, lineHeight = 22.sp, letterSpacing = 0.sp),
            bodyMedium = baselineTypography.bodyMedium.copy(fontFamily = f, fontSize = 14.sp, lineHeight = 20.sp, letterSpacing = 0.sp),
            bodySmall = baselineTypography.bodySmall.copy(fontFamily = f, fontSize = 12.5.sp, lineHeight = 17.sp, letterSpacing = 0.sp),
            labelLarge = baselineTypography.labelLarge.copy(fontFamily = f, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
            labelMedium = baselineTypography.labelMedium.copy(fontFamily = f, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
            labelSmall = baselineTypography.labelSmall.copy(fontFamily = f, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.4.sp),
        )
    MaterialTheme(
        colorScheme = colorScheme,
        typography = appTypography,
        content = content,
    )


}
