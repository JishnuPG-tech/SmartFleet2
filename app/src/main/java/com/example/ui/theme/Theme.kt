package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.example.i18n.AppLanguage

@Composable
fun SmartFleetVahanTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    language: AppLanguage = AppLanguage.EN,
    largeText: Boolean = false,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val vahanColors = if (useDark) VahanDarkColors else VahanLightColors
    val m3Scheme = if (useDark) {
        darkColorScheme(
            primary = vahanColors.brand,
            onPrimary = vahanColors.onBrand,
            primaryContainer = vahanColors.brandContainer,
            onPrimaryContainer = vahanColors.inkPrimary,
            secondary = vahanColors.statusWarning,
            background = vahanColors.background,
            onBackground = vahanColors.inkPrimary,
            surface = vahanColors.surface,
            onSurface = vahanColors.inkPrimary,
            surfaceVariant = vahanColors.surfaceElevated,
            onSurfaceVariant = vahanColors.inkSecondary,
            outline = vahanColors.border,
            error = vahanColors.statusDanger,
            onError = vahanColors.onBrand,
        )
    } else {
        lightColorScheme(
            primary = vahanColors.brand,
            onPrimary = vahanColors.onBrand,
            primaryContainer = vahanColors.brandContainer,
            onPrimaryContainer = vahanColors.inkPrimary,
            secondary = vahanColors.statusWarning,
            background = vahanColors.background,
            onBackground = vahanColors.inkPrimary,
            surface = vahanColors.surface,
            onSurface = vahanColors.inkPrimary,
            surfaceVariant = vahanColors.surfaceSubtle,
            onSurfaceVariant = vahanColors.inkSecondary,
            outline = vahanColors.border,
            error = vahanColors.statusDanger,
            onError = vahanColors.onBrand,
        )
    }

    CompositionLocalProvider(LocalVahanColors provides vahanColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = buildVahanTypography(language, largeText),
            content = content,
        )
    }
}
