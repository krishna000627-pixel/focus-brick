package com.focusbrick.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.focusbrick.R

/**
 * "Quiet Focus" — midnight ink, frosted glass, one soft indigo bloom.
 * Inspired by the calm dark palettes of Opal / ScreenZen with warm coin gold.
 */
val InkBg = Color(0xFF0B0D14)
val InkDeep = Color(0xFF070910)
val Frost = Color(0xFF161A24)
val FrostHi = Color(0xFF1E2330)
val FrostText = Color(0xFF2A3040)
val Hairline = Color(0xFFFFFFFF).copy(alpha = 0.08f)
val HairlineSolid = Color(0xFF2A3040)

val Gold = Color(0xFFE8B86D)
val GoldSoft = Color(0xFFE8B86D).copy(alpha = 0.14f)
val Periwinkle = Color(0xFF9DB4F5)
val PeriwinkleGlow = Color(0xFF6B6BE8)
val Sage = Color(0xFF86EFAC)
val SageSoft = Color(0xFF86EFAC).copy(alpha = 0.14f)
val Rose = Color(0xFFF4A0A0)
val RoseSoft = Color(0xFFF4A0A0).copy(alpha = 0.14f)
val Cream = Color(0xFFF3F1EC)
val Muted = Color(0xFF8E97AB)
val Dim = Color(0xFF5E667A)

val Outfit = FontFamily(Font(R.font.outfit_variable))
val InstrumentSerif = FontFamily(
    Font(R.font.instrument_serif_regular),
    Font(R.font.instrument_serif_italic, style = FontStyle.Italic),
)

private val QuietDark = darkColorScheme(
    primary = Periwinkle,
    onPrimary = InkDeep,
    secondary = Gold,
    onSecondary = InkDeep,
    tertiary = Sage,
    onTertiary = InkDeep,
    background = InkBg,
    onBackground = Cream,
    surface = Frost,
    onSurface = Cream,
    surfaceVariant = FrostHi,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = InkDeep,
    surfaceContainerLow = InkBg,
    surfaceContainer = Frost,
    surfaceContainerHigh = FrostHi,
    surfaceContainerHighest = FrostText,
    outline = HairlineSolid,
    outlineVariant = Color(0xFF222736),
    error = Rose,
    onError = InkDeep,
)

val QuietTypography = Typography(
    displayLarge = TextStyle(fontFamily = InstrumentSerif, fontWeight = FontWeight.Normal, fontSize = 76.sp, lineHeight = 80.sp, letterSpacing = (-1.5).sp),
    displayMedium = TextStyle(fontFamily = InstrumentSerif, fontWeight = FontWeight.Normal, fontSize = 52.sp, lineHeight = 58.sp, letterSpacing = (-1).sp),
    displaySmall = TextStyle(fontFamily = InstrumentSerif, fontWeight = FontWeight.Normal, fontSize = 38.sp, lineHeight = 44.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = InstrumentSerif, fontWeight = FontWeight.Normal, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleLarge = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    titleMedium = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 21.sp),
    bodyLarge = TextStyle(fontFamily = Outfit, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Outfit, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Outfit, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 1.4.sp),
    labelSmall = TextStyle(fontFamily = Outfit, fontWeight = FontWeight.Medium, fontSize = 10.sp, letterSpacing = 1.1.sp),
)

@Composable
fun FocusBrickTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = QuietDark,
        typography = QuietTypography,
        content = content
    )
}
