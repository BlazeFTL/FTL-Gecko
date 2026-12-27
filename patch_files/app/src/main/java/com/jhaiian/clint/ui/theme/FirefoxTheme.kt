package com.jhaiian.clint.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

const val FIREFOX_ACCENT = "firefox"
const val FIREFOX_RED_ACCENT = "firefox_red"
const val FIREFOX_BLUE_ACCENT = "firefox_blue"

internal fun isFirefoxAccent(accent: String?): Boolean =
    accent == FIREFOX_ACCENT || accent == FIREFOX_RED_ACCENT || accent == FIREFOX_BLUE_ACCENT

private class FirefoxTones(
    val light: Long,
    val dark: Long,
    val onDark: Long,
    val lightPopup: Long,
    val darkPopup: Long
)

internal fun firefoxTheme(accent: String, isLight: Boolean): ClintResolvedTheme {
    val tones = when (accent) {
        FIREFOX_RED_ACCENT -> FirefoxTones(0xFFC9233F, 0xFFFFB3B4, 0xFF68000F, 0xFFFCEFF0, 0xFF2F2528)
        FIREFOX_BLUE_ACCENT -> FirefoxTones(0xFF1A64D6, 0xFFADC6FF, 0xFF002E69, 0xFFEEF3FD, 0xFF242A38)
        else -> FirefoxTones(0xFF6D3AE8, 0xFFCFBCFF, 0xFF330F7A, 0xFFF3EEFC, 0xFF2A2638)
    }
    fun pick(light: Long, dark: Long) = Color(if (isLight) light else dark)
    val scheme = if (isLight) lightColorScheme() else darkColorScheme()
    val bg = pick(0xFFF7F6FB, 0xFF1C1928)
    val text = pick(0xFF180E30, 0xFFF4F1FA)
    val primary = pick(tones.light, tones.dark)
    val onPrimary = pick(0xFFFFFFFF, tones.onDark)
    val line = pick(0xFFE3E2E7, 0xFF3A364A)
    return ClintResolvedTheme(
        primary = primary,
        onPrimary = onPrimary,
        surface = bg,
        onSurface = text,
        background = bg,
        statusBar = bg,
        navigationBar = bg,
        addressBar = pick(0xFFE3E2E7, 0xFF322E42),
        popupBackground = pick(tones.lightPopup, tones.darkPopup),
        popupText = text,
        popupStroke = line,
        popupCheck = primary,
        secondaryText = pick(0xFF5C546D, 0xFFBDB7CC),
        divider = line,
        surfaceVariant = pick(0xFFEAE8EF, 0xFF363246),
        buttonBackground = primary,
        buttonTextColor = onPrimary,
        buttonIconTint = onPrimary,
        iconTint = pick(0xFF5C546D, 0xFFCFC9DE),
        cardBackground = pick(0xFFFFFFFF, 0xFF262233),
        error = pick(0xFFC52D4F, 0xFFFF8AA0),
        errorContainer = scheme.errorContainer,
        onErrorContainer = scheme.onErrorContainer,
        isLight = isLight
    )
}
