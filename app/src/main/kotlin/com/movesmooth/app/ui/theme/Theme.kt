package com.movesmooth.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.movesmooth.core.model.TravelMode

private val Light = lightColorScheme(
    primary = Color(0xFF1C3FD1),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E8FF),
    onPrimaryContainer = Color(0xFF0B1F75),
    secondaryContainer = Color(0xFFE3E8FF),
    onSecondaryContainer = Color(0xFF0B1F75),
    background = Color(0xFFF5F7FA),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFE9EDF3),
    onSurfaceVariant = Color(0xFF4A5567),
    outline = Color(0xFF7A869A),
    outlineVariant = Color(0xFFD5DBE5),
    errorContainer = Color(0xFFFFE4DE),
    onErrorContainer = Color(0xFF7A1E0A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFAFBEFF),
    onPrimary = Color(0xFF0A1C66),
    primaryContainer = Color(0xFF24368A),
    onPrimaryContainer = Color(0xFFE3E8FF),
    secondaryContainer = Color(0xFF24368A),
    onSecondaryContainer = Color(0xFFE3E8FF),
    background = Color(0xFF0E131C),
    onBackground = Color(0xFFE8ECF3),
    surface = Color(0xFF171E2A),
    onSurface = Color(0xFFE8ECF3),
    surfaceVariant = Color(0xFF242D3C),
    onSurfaceVariant = Color(0xFFAEB9CB),
    outline = Color(0xFF7F8BA0),
    outlineVariant = Color(0xFF344055),
    errorContainer = Color(0xFF6B2413),
    onErrorContainer = Color(0xFFFFE4DE),
)

@Composable
fun MoveSmoothTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}

/** Line colours, used like a transit map. An icon or name always sits beside them. */
@Composable
fun TravelMode.color(): Color {
    val dark = isSystemInDarkTheme()
    return when (this) {
        TravelMode.WALK -> if (dark) Color(0xFF8D99AE) else Color(0xFF7A869A)
        TravelMode.RIDE_HAIL -> if (dark) Color(0xFFE8ECF3) else Color(0xFF111827)
        TravelMode.TRAIN -> if (dark) Color(0xFFFF8A80) else Color(0xFFC62839)
        TravelMode.METRO -> if (dark) Color(0xFF7CC4FF) else Color(0xFF0070B8)
        TravelMode.BUS -> if (dark) Color(0xFFFFC247) else Color(0xFFB45F00)
        TravelMode.DRIVE -> if (dark) Color(0xFF7ED6A5) else Color(0xFF1B7A4B)
    }
}
