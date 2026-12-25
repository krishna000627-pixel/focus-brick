package com.focusbrick.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Amber = Color(0xFFF59E0B)
private val AmberDark = Color(0xFFFBBF24)
private val Ink = Color(0xFF111827)
private val SurfaceDark = Color(0xFF0B1220)
private val SurfaceCard = Color(0xFF151C2C)
private val Green = Color(0xFF34D399)
private val Red = Color(0xFFF87171)

val FocusGreen = Green
val FocusRed = Red
val FocusAmber = Amber

private val DarkColors = darkColorScheme(
    primary = AmberDark,
    onPrimary = Ink,
    secondary = Color(0xFF93C5FD),
    background = SurfaceDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceCard,
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFFCBD5E1),
    error = Red,
)

private val LightColors = lightColorScheme(
    primary = Amber,
    onPrimary = Color.White,
    secondary = Color(0xFF2563EB),
    background = Color(0xFFFFFBF2),
    surface = Color(0xFFFFFBF2),
    surfaceVariant = Color(0xFFF3EFE6),
    onBackground = Ink,
    onSurface = Ink,
)

@Composable
fun FocusBrickTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = Typography(), content = content)
}
