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
    val success: Color,
    val danger: Color,
    val warning: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color
)

object BudgetPalettes {
    val Dark = BudgetPalette(
        isLight = false,
        bg = Color(22, 22, 30),
        headerBg = Color(16, 16, 22),
        card = Color(32, 32, 44),
        cardAlt = Color(38, 38, 52),
        input = Color(44, 44, 60),
        accent = Color(110, 168, 210),
        success = Color(85, 180, 140),
        danger = Color(200, 95, 95),
        warning = Color(205, 165, 75),
        textPrimary = Color(255, 255, 255),
        textSecondary = Color(130, 130, 152),
        border = Color(58, 58, 78)
    )

    val DarkAmoled = BudgetPalette(
        isLight = false,
        bg = Color(0, 0, 0),
        headerBg = Color(0, 0, 0),
        card = Color(10, 10, 14),
        cardAlt = Color(18, 18, 24),
        input = Color(20, 20, 28),
        accent = Color(100, 175, 230),
        success = Color(80, 195, 145),
        danger = Color(220, 95, 95),
        warning = Color(220, 175, 70),
        textPrimary = Color(255, 255, 255),
        textSecondary = Color(142, 142, 165),
        border = Color(38, 38, 52)
    )

    val Light = BudgetPalette(
        isLight = true,
        bg = Color(238, 238, 245),
        headerBg = Color(225, 225, 236),
        card = Color(250, 250, 254),
        cardAlt = Color(242, 242, 250),
        input = Color(228, 228, 238),
        accent = Color(90, 130, 190),
        success = Color(75, 158, 105),
        danger = Color(188, 75, 75),
        warning = Color(180, 130, 40),
        textPrimary = Color(40, 40, 55),
        textSecondary = Color(110, 110, 130),
        border = Color(208, 208, 220)
    )

    val MidnightBlue = BudgetPalette(
        isLight = false,
        bg = Color(18, 22, 48),
        headerBg = Color(12, 15, 35),
        card = Color(25, 32, 65),
        cardAlt = Color(30, 38, 76),
        input = Color(32, 42, 82),
        accent = Color(110, 155, 210),
        success = Color(80, 175, 140),
        danger = Color(195, 100, 100),
        warning = Color(200, 165, 75),
        textPrimary = Color(200, 210, 235),
        textSecondary = Color(120, 135, 170),
        border = Color(45, 58, 105)
    )

    val ForestGreen = BudgetPalette(
        isLight = false,
        bg = Color(22, 32, 24),
        headerBg = Color(15, 22, 17),
        card = Color(30, 44, 33),
        cardAlt = Color(35, 52, 39),
        input = Color(38, 58, 42),
        accent = Color(95, 175, 120),
        success = Color(120, 190, 145),
        danger = Color(190, 95, 90),
        warning = Color(190, 165, 75),
        textPrimary = Color(200, 225, 205),
        textSecondary = Color(120, 158, 128),
        border = Color(50, 80, 56)
    )

    val WarmSunset = BudgetPalette(
        isLight = false,
        bg = Color(32, 22, 18),
        headerBg = Color(22, 14, 10),
        card = Color(46, 30, 22),
        cardAlt = Color(54, 35, 26),
        input = Color(60, 38, 28),
        accent = Color(205, 128, 80),
        success = Color(100, 175, 125),
        danger = Color(195, 100, 95),
        warning = Color(200, 170, 80),
        textPrimary = Color(238, 220, 205),
        textSecondary = Color(165, 128, 105),
        border = Color(88, 55, 38)
    )

    fun forTheme(theme: ThemeName): BudgetPalette = when (theme) {
        ThemeName.Dark -> Dark
        ThemeName.DarkAmoled -> DarkAmoled
        ThemeName.Light -> Light
        ThemeName.MidnightBlue -> MidnightBlue
        ThemeName.ForestGreen -> ForestGreen
        ThemeName.WarmSunset -> WarmSunset
    }
}
