package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val StudioDarkColorScheme = darkColorScheme(
    primary = AmberOnAir,
    onPrimary = AmberInk,
    primaryContainer = AmberContainerDark,
    onPrimaryContainer = AmberOnContainerDark,
    secondary = EmeraldLive,
    onSecondary = EmeraldInk,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = SkyTelemetry,
    onTertiary = SkyInk,
    tertiaryContainer = SkyContainerDark,
    onTertiaryContainer = SkyOnContainerDark,
    background = StudioObsidian,
    onBackground = StudioTextPrimary,
    surface = StudioSlate,
    onSurface = StudioTextPrimary,
    surfaceVariant = StudioCard,
    onSurfaceVariant = StudioTextMuted,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurfaceLow,
    surfaceContainer = StudioCard,
    surfaceContainerHigh = StudioCardHigh,
    surfaceContainerHighest = StudioCardHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineVariant,
    error = StudioError,
)

private val StudioLightColorScheme = lightColorScheme(
    primary = AmberLight,
    onPrimary = PaperSurface,
    primaryContainer = AmberLightContainer,
    onPrimaryContainer = AmberOnLightContainer,
    secondary = EmeraldLight,
    onSecondary = PaperSurface,
    secondaryContainer = EmeraldLightContainer,
    onSecondaryContainer = EmeraldOnLightContainer,
    tertiary = SkyLight,
    onTertiary = PaperSurface,
    tertiaryContainer = SkyLightContainer,
    onTertiaryContainer = SkyOnLightContainer,
    background = PaperBackground,
    onBackground = PaperTextPrimary,
    surface = PaperSurface,
    onSurface = PaperTextPrimary,
    surfaceVariant = PaperSurfaceHigh,
    onSurfaceVariant = PaperTextMuted,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = PaperSurfaceLow,
    surfaceContainer = PaperSurface,
    surfaceContainerHigh = PaperSurfaceHigh,
    surfaceContainerHighest = PaperSurfaceHighest,
    outline = PaperOutline,
    outlineVariant = PaperOutlineVariant,
    error = PaperError,
)

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun SuaraKuTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content,
    )
}
