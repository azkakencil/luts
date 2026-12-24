package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class GlassEffectMode { FULL, LIGHT, OFF }

val LocalGlassMode = staticCompositionLocalOf { GlassEffectMode.FULL }
val LocalReduceMotion = staticCompositionLocalOf { false }
val LocalIsDarkMode = staticCompositionLocalOf { false }

private val LutStudioLightColorScheme = lightColorScheme(
    primary = LabBlack,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3ECFF),
    onPrimaryContainer = LabInkPrimary,
    secondary = LabBlue,
    onSecondary = Color.White,
    secondaryContainer = LabBlueSoft.copy(alpha = 0.22f),
    onSecondaryContainer = LabInkPrimary,
    tertiary = LabBlueSoft,
    onTertiary = LabInkPrimary,
    background = LabBackground,
    onBackground = LabInkPrimary,
    surface = LabSurface,
    onSurface = LabInkPrimary,
    surfaceVariant = LabSurfaceSubtle,
    onSurfaceVariant = LabInkSecondary,
    outline = LabOutline,
    outlineVariant = Color(0x140E1530),
    error = LabCoral,
    onError = Color.White
)

private val LutStudioDarkColorScheme = darkColorScheme(
    primary = Color(0xFFF3F6FC),
    onPrimary = Color(0xFF0B0B0F),
    primaryContainer = Color(0xFF232A3A),
    onPrimaryContainer = Color(0xFFF3F6FC),
    secondary = LabBlueSoft,
    onSecondary = Color(0xFF0E1530),
    secondaryContainer = Color(0xFF1F2D54),
    onSecondaryContainer = Color(0xFFE3ECFF),
    tertiary = LabBlue,
    onTertiary = Color.White,
    background = Color(0xFF0D1017),
    onBackground = Color(0xFFF3F6FC),
    surface = Color(0xFF151923),
    onSurface = Color(0xFFF3F6FC),
    surfaceVariant = Color(0xFF1F2533),
    onSurfaceVariant = Color(0xFFA0ABBF),
    outline = Color(0x33FFFFFF),
    outlineVariant = Color(0x1FFFFFFF),
    error = LabCoral,
    onError = Color.White
)

// Panel: 28dp, Card: 20dp, Chips/Buttons: pill (50%)
val LutStudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun LutStudioTheme(
    glassMode: GlassEffectMode = GlassEffectMode.FULL,
    reduceMotion: Boolean = false,
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalGlassMode provides glassMode,
        LocalReduceMotion provides reduceMotion,
        LocalIsDarkMode provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) LutStudioDarkColorScheme else LutStudioLightColorScheme,
            typography = LutStudioTypography,
            shapes = LutStudioShapes,
            content = content
        )
    }
}
