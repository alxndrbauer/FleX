package com.flex.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Theme-aware semantic colors for day types, work locations, and neutral heatmap surfaces.
 * Provided via [LocalFlexColors] inside [FlexTheme].
 */
@Immutable
data class FlexSemanticColors(
    val isDark: Boolean,
    val officeText: Color,
    val homeOfficeText: Color,
    val saturdayBonusText: Color,
    val businessTripText: Color,
    val vacationText: Color,
    val specialVacationText: Color,
    val flexDayText: Color,
    val sickDayText: Color,
    val overtimeDayText: Color,
    val neutralMutedSurface: Color = Color(0xFF808080)
)

val LightFlexColors = FlexSemanticColors(
    isDark = false,
    officeText = Color(0xFF185ABC),
    homeOfficeText = Color(0xFF137333),
    saturdayBonusText = Color(0xFFB71C1C),
    businessTripText = Color(0xFF00695C),
    vacationText = Color(0xFF7A5900),
    specialVacationText = Color(0xFF8D4E00),
    flexDayText = Color(0xFF49454F),
    sickDayText = Color(0xFF8D4E00),
    overtimeDayText = Color(0xFF6A1B9A)
)

val DarkFlexColors = FlexSemanticColors(
    isDark = true,
    officeText = Color(0xFF8AB4F8),
    homeOfficeText = Color(0xFF81C995),
    saturdayBonusText = Color(0xFFF28B82),
    businessTripText = Color(0xFF80CBC4),
    vacationText = Color(0xFFFDD663),
    specialVacationText = Color(0xFFFFB74D),
    flexDayText = Color(0xFFBDC1C6),
    sickDayText = Color(0xFFFFB74D),
    overtimeDayText = Color(0xFFCE93D8)
)

val LocalFlexColors = staticCompositionLocalOf { LightFlexColors }
