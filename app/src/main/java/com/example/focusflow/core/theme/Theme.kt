package com.example.focusflow.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.focusflow.core.data.preferences.AccentColor
import com.example.focusflow.core.data.preferences.ThemeMode

@Composable
fun isFocusFlowDarkTheme(themeMode: ThemeMode): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun FocusFlowTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accentColor: AccentColor = AccentColor.INDIGO,
    content: @Composable () -> Unit
) {
    val darkTheme = isFocusFlowDarkTheme(themeMode)

    val (primary, container) = when (accentColor) {
        AccentColor.INDIGO -> IndigoPrimary to IndigoContainer
        AccentColor.EMERALD -> EmeraldPrimary to EmeraldContainer
        AccentColor.CORAL -> CoralPrimary to CoralContainer
        AccentColor.AMBER -> AmberPrimary to AmberContainer
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.28f),
            onPrimaryContainer = Color.White,
            secondary = EmeraldPrimary,
            onSecondary = Color.White,
            secondaryContainer = EmeraldPrimary.copy(alpha = 0.26f),
            onSecondaryContainer = Color(0xFFD1FAE5),
            tertiary = AmberPrimary,
            background = Color(0xFF0F172A),
            onBackground = Color(0xFFF1F5F9),
            surface = Color(0xFF1E293B),
            onSurface = Color(0xFFF1F5F9),
            surfaceVariant = Color(0xFF334155),
            onSurfaceVariant = Color(0xFFCBD5E1),
            outline = Color(0xFF64748B),
            outlineVariant = Color(0xFF475569)
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = primary,
            secondary = EmeraldPrimary,
            onSecondary = Color.White,
            secondaryContainer = EmeraldContainer,
            onSecondaryContainer = Color(0xFF065F46),
            tertiary = AmberPrimary,
            background = Color(0xFFF8FAFC),
            onBackground = Color(0xFF0F172A),
            surface = Color.White,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFF1F5F9),
            onSurfaceVariant = Color(0xFF475569),
            outline = Color(0xFF94A3B8),
            outlineVariant = Color(0xFFCBD5E1)
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FocusFlowTypography,
        content = content
    )
}
