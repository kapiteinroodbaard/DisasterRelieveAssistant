package org.disasterrelieveassistant.ui

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import org.disasterrelieveassistant.data.ThemeMode

private val Red = Color(0xFFC62828)

private val LightColors = lightColorScheme(
    primary = Red, onPrimary = Color.White, primaryContainer = Color(0xFFFFCDD2), onPrimaryContainer = Color(0xFF410002),
    secondary = Color(0xFFEF6C00), secondaryContainer = Color(0xFFFFDCC2), onSecondaryContainer = Color(0xFF2E1500),
    onSurfaceVariant = Color(0xFF3F3A3B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFEF9A9A), onPrimary = Color(0xFF5F1412), primaryContainer = Color(0xFF8E1F1C), onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFFFCC80), onSecondary = Color(0xFF4A2800), secondaryContainer = Color(0xFF6A3C00), onSecondaryContainer = Color(0xFFFFDCC2),
    background = Color(0xFF151313), surface = Color(0xFF151313),
    surfaceVariant = Color(0xFF3A3434), onSurfaceVariant = Color(0xFFD8C2C0),
)

/**
 * Grotere tekst voor gebruik onder stress (spec app-usability "Leesbare tekst"): gewone tekst minimaal 16sp,
 * hints (bodySmall) en kleine labels minimaal 14sp.
 */
private val Base = Typography()
private val AppTypography = Base.copy(
    bodyMedium = Base.bodyMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
    bodySmall = Base.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = Base.labelMedium.copy(fontSize = 14.sp, lineHeight = 18.sp),
    labelSmall = Base.labelSmall.copy(fontSize = 13.sp, lineHeight = 16.sp),
)

/** Of de app in donkere modus staat (ook voor de kaartstijl). */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun DraTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, typography = AppTypography, content = content)
    }
}
