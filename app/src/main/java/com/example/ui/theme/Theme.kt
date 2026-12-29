package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

val LocalIsDarkGlass = staticCompositionLocalOf { true }

private val DarkColorScheme = darkColorScheme(
    primary = Cyan400,
    onPrimary = Sapphire950,
    primaryContainer = Color(0xFF103A63),
    onPrimaryContainer = Cyan200,
    secondary = Mint400,
    onSecondary = Sapphire950,
    secondaryContainer = Color(0xFF123B45),
    onSecondaryContainer = Mint300,
    tertiary = AuroraViolet,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkInkPrimary,
    surface = Color(0xFF0A1A32),
    onSurface = DarkInkPrimary,
    surfaceVariant = Color(0xFF142A4A),
    onSurfaceVariant = DarkInkSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0x28FFFFFF),
    error = CallCoral,
    onError = Color(0xFF2D0A10),
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF082F49),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = AuroraIndigo,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = InkPrimary,
    surface = Color(0xFFFFFFFF),
    onSurface = InkPrimary,
    surfaceVariant = Color(0xFFE7F2FA),
    onSurfaceVariant = InkSecondary,
    outline = Color(0xFFC4D8EA),
    outlineVariant = Color(0xFFDCEAF5),
    error = Color(0xFFE11D48),
    onError = Color.White,
)

val CipherShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun CipherChatTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalIsDarkGlass provides darkTheme) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CipherTypography,
            shapes = CipherShapes,
            content = content
        )
    }
}
