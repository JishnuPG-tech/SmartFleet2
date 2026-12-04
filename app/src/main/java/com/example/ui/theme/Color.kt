package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    LIGHT,
    DARK,
    SYSTEM,
}

@Immutable
data class VahanColors(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val border: Color,
    val borderStrong: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val brand: Color,
    val brandContainer: Color,
    val onBrand: Color,
    val navyHeader: Color,
    val onNavyHeader: Color,
    val statusSuccess: Color,
    val statusSuccessBg: Color,
    val statusWarning: Color,
    val statusWarningBg: Color,
    val statusDanger: Color,
    val statusDangerBg: Color,
    val statusInfo: Color,
    val statusInfoBg: Color,
)

/**
 * High-Contrast Daylight Cabin Industrial Palette (>= 7:1 primary ink contrast)
 */
val VahanLightColors = VahanColors(
    isDark = false,
    background = Color(0xFFF1F5F9),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFFFFFFF),
    surfaceSubtle = Color(0xFFE2E8F0),
    border = Color(0xFFCBD5E1),
    borderStrong = Color(0xFF94A3B8),
    inkPrimary = Color(0xFF0B192C),
    inkSecondary = Color(0xFF334155),
    inkMuted = Color(0xFF475569),
    brand = Color(0xFF047857),
    brandContainer = Color(0xFFD1FAE5),
    onBrand = Color(0xFFFFFFFF),
    navyHeader = Color(0xFF0B192C),
    onNavyHeader = Color(0xFFF8FAFC),
    statusSuccess = Color(0xFF047857),
    statusSuccessBg = Color(0xFFD1FAE5),
    statusWarning = Color(0xFFB45309),
    statusWarningBg = Color(0xFFFEF3C7),
    statusDanger = Color(0xFFB91C1C),
    statusDangerBg = Color(0xFFFEE2E2),
    statusInfo = Color(0xFF1D4ED8),
    statusInfoBg = Color(0xFFDBEAFE),
)

/**
 * High-Contrast Night Highway Industrial Palette (anti-glare dark steel + luminous accents)
 */
val VahanDarkColors = VahanColors(
    isDark = true,
    background = Color(0xFF090E17),
    surface = Color(0xFF111827),
    surfaceElevated = Color(0xFF1E293B),
    surfaceSubtle = Color(0xFF172033),
    border = Color(0xFF334155),
    borderStrong = Color(0xFF475569),
    inkPrimary = Color(0xFFF8FAFC),
    inkSecondary = Color(0xFFCBD5E1),
    inkMuted = Color(0xFF94A3B8),
    brand = Color(0xFF10B981),
    brandContainer = Color(0xFF064E3B),
    onBrand = Color(0xFF031A12),
    navyHeader = Color(0xFF050A12),
    onNavyHeader = Color(0xFFF8FAFC),
    statusSuccess = Color(0xFF34D399),
    statusSuccessBg = Color(0xFF064E3B),
    statusWarning = Color(0xFFFBBF24),
    statusWarningBg = Color(0xFF451A03),
    statusDanger = Color(0xFFF87171),
    statusDangerBg = Color(0xFF450A0A),
    statusInfo = Color(0xFF60A5FA),
    statusInfoBg = Color(0xFF172554),
)

val LocalVahanColors = staticCompositionLocalOf { VahanLightColors }
