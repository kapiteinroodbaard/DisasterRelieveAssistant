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

/*
 * Knoppen en links zijn donkerblauw; rood (error) en oranje/geel (tertiary) zijn alleen voor waarschuwingen, zodat een
 * gewone knop niet op een alarm lijkt. Secondary (blauwgrijs) is voor rustige informatie (Notice INFO, SavedLine).
 */
internal val LightColors = lightColorScheme(
    primary = Color(0xFF1D4E89), onPrimary = Color.White, primaryContainer = Color(0xFFD6E3FF), onPrimaryContainer = Color(0xFF001B3E),
    secondary = Color(0xFF535F70), onSecondary = Color.White, secondaryContainer = Color(0xFFD7E3F7), onSecondaryContainer = Color(0xFF101C2B),
    tertiary = Color(0xFF7A5900), onTertiary = Color.White, tertiaryContainer = Color(0xFFFFDF9E), onTertiaryContainer = Color(0xFF261A00),
    background = Color(0xFFFDFBFF), surface = Color(0xFFFDFBFF),
    surfaceVariant = Color(0xFFE0E2EC), onSurfaceVariant = Color(0xFF43474E), outline = Color(0xFF74777F),
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFA8C8FF), onPrimary = Color(0xFF003062), primaryContainer = Color(0xFF1D4E89), onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = Color(0xFFBBC7DB), onSecondary = Color(0xFF253140), secondaryContainer = Color(0xFF3B4858), onSecondaryContainer = Color(0xFFD7E3F7),
    tertiary = Color(0xFFEEC048), onTertiary = Color(0xFF402D00), tertiaryContainer = Color(0xFF5C4300), onTertiaryContainer = Color(0xFFFFDF9E),
    background = Color(0xFF121316), surface = Color(0xFF121316),
    surfaceVariant = Color(0xFF43474E), onSurfaceVariant = Color(0xFFC4C6D0), outline = Color(0xFF8E9099),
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
