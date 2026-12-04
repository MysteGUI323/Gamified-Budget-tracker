package com.studentbudget.tracker.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.studentbudget.tracker.model.ThemeName

@Immutable
data class BudgetPalette(
    val isLight: Boolean,
    val bg: Color,
    val headerBg: Color,
    val card: Color,
    val cardAlt: Color,
    val input: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    /** Gold used for XP, levels and rank badges. */
    val xp: Color,
    val onXp: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color
)

object BudgetPalettes {
    val Dark = BudgetPalette(
        isLight = false,
        bg = Color(0xFF0F1117),
        headerBg = Color(0xFF0F1117),
        card = Color(0xFF181B24),
        cardAlt = Color(0xFF1F2330),
        input = Color(0xFF222634),
        accent = Color(0xFF7C9CFF),
        onAccent = Color(0xFF0B1030),
        success = Color(0xFF3DD68C),
        danger = Color(0xFFFF5C6C),
        warning = Color(0xFFF5A524),
        xp = Color(0xFFFFC53D),
        onXp = Color(0xFF2A1C00),
        textPrimary = Color(0xFFF2F4FA),
        textSecondary = Color(0xFF8C93A8),
        border = Color(0xFF2A2F3D)
    )

    val DarkAmoled = BudgetPalette(
        isLight = false,
        bg = Color(0xFF000000),
        headerBg = Color(0xFF000000),
        card = Color(0xFF0C0D12),
        cardAlt = Color(0xFF14161D),
        input = Color(0xFF16181F),
        accent = Color(0xFF7C9CFF),
        onAccent = Color(0xFF0B1030),
        success = Color(0xFF3DD68C),
        danger = Color(0xFFFF5C6C),
        warning = Color(0xFFF5A524),
        xp = Color(0xFFFFC53D),
        onXp = Color(0xFF2A1C00),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFF8A90A3),
        border = Color(0xFF1F222C)
    )

    val Light = BudgetPalette(
        isLight = true,
        bg = Color(0xFFF4F5FA),
        headerBg = Color(0xFFF4F5FA),
        card = Color(0xFFFFFFFF),
        cardAlt = Color(0xFFF0F2F8),
        input = Color(0xFFF0F2F8),
        accent = Color(0xFF4F6BED),
        onAccent = Color(0xFFFFFFFF),
        success = Color(0xFF16A36A),
        danger = Color(0xFFE5484D),
        warning = Color(0xFFD9840B),
        xp = Color(0xFFE0A100),
        onXp = Color(0xFF2A1C00),
        textPrimary = Color(0xFF1A1D29),
        textSecondary = Color(0xFF666D82),
        border = Color(0xFFE1E4EE)
    )

    fun forTheme(theme: ThemeName): BudgetPalette = when (theme) {
        ThemeName.Dark -> Dark
        ThemeName.DarkAmoled -> DarkAmoled
        ThemeName.Light -> Light
    }
}
