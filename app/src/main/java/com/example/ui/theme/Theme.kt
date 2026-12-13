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

data class FieldStatusColors(
    val beforeAccent: Color,
    val beforeContainer: Color,
    val onBeforeContainer: Color,
    val afterAccent: Color,
    val afterContainer: Color,
    val onAfterContainer: Color,
    val urgentAccent: Color,
    val urgentContainer: Color,
    val onUrgentContainer: Color
)

private val LightFieldStatusColors = FieldStatusColors(
    beforeAccent = AmberBefore,
    beforeContainer = AmberBeforeContainer,
    onBeforeContainer = OnAmberBeforeContainer,
    afterAccent = EmeraldAfter,
    afterContainer = EmeraldAfterContainer,
    onAfterContainer = OnEmeraldAfterContainer,
    urgentAccent = UrgentRed,
    urgentContainer = UrgentRedContainer,
    onUrgentContainer = OnUrgentRedContainer
)

private val DarkFieldStatusColors = FieldStatusColors(
    beforeAccent = AmberBeforeDark,
    beforeContainer = AmberBeforeContainerDark,
    onBeforeContainer = OnAmberBeforeContainerDark,
    afterAccent = EmeraldAfterDark,
    afterContainer = EmeraldAfterContainerDark,
    onAfterContainer = OnEmeraldAfterContainerDark,
    urgentAccent = UrgentRedDark,
    urgentContainer = UrgentRedContainerDark,
    onUrgentContainer = OnUrgentRedContainerDark
)

val LocalFieldStatusColors = staticCompositionLocalOf { LightFieldStatusColors }

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CobaltContainerLight,
    onPrimaryContainer = OnCobaltContainerLight,
    secondary = AmberBefore,
    onSecondary = Color.White,
    secondaryContainer = AmberBeforeContainer,
    onSecondaryContainer = OnAmberBeforeContainer,
    tertiary = EmeraldAfter,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldAfterContainer,
    onTertiaryContainer = OnEmeraldAfterContainer,
    background = FieldBackgroundLight,
    onBackground = FieldInkPrimaryLight,
    surface = FieldSurfaceLight,
    onSurface = FieldInkPrimaryLight,
    surfaceVariant = FieldSurfaceVariantLight,
    onSurfaceVariant = FieldInkSecondaryLight,
    outline = FieldOutlineLight,
    error = UrgentRed,
    onError = Color.White,
    errorContainer = UrgentRedContainer,
    onErrorContainer = OnUrgentRedContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = Color(0xFF0A1936),
    primaryContainer = CobaltContainerDark,
    onPrimaryContainer = OnCobaltContainerDark,
    secondary = AmberBeforeDark,
    onSecondary = Color(0xFF331800),
    secondaryContainer = AmberBeforeContainerDark,
    onSecondaryContainer = OnAmberBeforeContainerDark,
    tertiary = EmeraldAfterDark,
    onTertiary = Color(0xFF00291B),
    tertiaryContainer = EmeraldAfterContainerDark,
    onTertiaryContainer = OnEmeraldAfterContainerDark,
    background = FieldBackgroundDark,
    onBackground = FieldInkPrimaryDark,
    surface = FieldSurfaceDark,
    onSurface = FieldInkPrimaryDark,
    surfaceVariant = FieldSurfaceVariantDark,
    onSurfaceVariant = FieldInkSecondaryDark,
    outline = FieldOutlineDark,
    error = UrgentRedDark,
    onError = Color(0xFF450A0A),
    errorContainer = UrgentRedContainerDark,
    onErrorContainer = OnUrgentRedContainerDark
)

private val FixLogShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FixLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkFieldStatusColors else LightFieldStatusColors

    CompositionLocalProvider(LocalFieldStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = FixLogTypography,
            shapes = FixLogShapes,
            content = content
        )
    }
}
