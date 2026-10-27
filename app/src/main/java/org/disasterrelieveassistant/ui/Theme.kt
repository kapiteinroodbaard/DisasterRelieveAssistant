package org.disasterrelieveassistant.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Red = Color(0xFFC62828)

@Composable
fun DraTheme(content: @Composable () -> Unit) {
    val scheme = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFFEF9A9A), secondary = Color(0xFFFFCC80))
    } else {
        lightColorScheme(primary = Red, secondary = Color(0xFFEF6C00), primaryContainer = Color(0xFFFFCDD2))
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
