package com.studentbudget.tracker.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.studentbudget.tracker.model.ThemeName

val LocalBudgetColors = staticCompositionLocalOf { BudgetPalettes.Dark }

object BudgetTheme {
    val colors: BudgetPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalBudgetColors.current
}

private val BudgetShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun StudentBudgetTheme(
    themeName: ThemeName,
    content: @Composable () -> Unit
) {
    val palette = BudgetPalettes.forTheme(themeName)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.success,
            onSecondary = Color.White,
            tertiary = palette.warning,
            onTertiary = Color.White,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.card,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardAlt,
            surfaceContainer = palette.card,
            surfaceContainerHigh = palette.cardAlt,
            surfaceContainerLow = palette.card,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            secondary = palette.success,
            onSecondary = Color.White,
            tertiary = palette.warning,
            onTertiary = Color(0xFF1A1200),
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.card,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.cardAlt,
            surfaceContainer = palette.card,
            surfaceContainerHigh = palette.cardAlt,
            surfaceContainerLow = palette.card,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.danger,
            onError = Color.White
        )
    }

    CompositionLocalProvider(LocalBudgetColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudentBudgetTypography,
            shapes = BudgetShapes,
            content = content
        )
    }
}
