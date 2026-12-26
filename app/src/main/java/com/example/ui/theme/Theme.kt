package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ObsidianColorScheme = darkColorScheme(
    primary = ElectricCrimson,
    onPrimary = OnElectricCrimson,
    primaryContainer = ElectricCrimsonContainer,
    onPrimaryContainer = Color(0xFFFFD9DF),
    secondary = CyanSignal,
    onSecondary = OnCyanSignal,
    secondaryContainer = CyanSignalContainer,
    onSecondaryContainer = Color(0xFFB3F3FF),
    tertiary = AmberGold,
    onTertiary = Color(0xFF281C00),
    tertiaryContainer = AmberGoldContainer,
    onTertiaryContainer = Color(0xFFFFE599),
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianVoid,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateHighlight,
    surfaceContainerHighest = Color(0xFF2D3348),
    outline = SlateBorder,
    outlineVariant = Color(0xFF1F2433),
    error = Color(0xFFFF5C75),
    onError = Color(0xFF3F0010),
    errorContainer = Color(0xFF42121D),
    onErrorContainer = Color(0xFFFFD9DF)
)

val CreatorPilotShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun CreatorPilotTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ObsidianColorScheme,
        typography = CreatorPilotTypography,
        shapes = CreatorPilotShapes,
        content = content
    )
}
