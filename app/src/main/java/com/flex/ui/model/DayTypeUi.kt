package com.flex.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.flex.domain.model.DayType
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.DarkFlexColors
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.FlexSemanticColors
import com.flex.ui.theme.LightFlexColors
import com.flex.ui.theme.OfficeColor
import com.flex.ui.theme.OvertimeDayColor
import com.flex.ui.theme.SaturdayBonusColor
import com.flex.ui.theme.SickDayColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor

/**
 * Single source of truth for [DayType] UI metadata (labels, icons, emojis, colors, descriptions).
 */
data class DayTypeUi(
    val type: DayType,
    val label: String,
    val pickerLabel: String,
    val emoji: String,
    val icon: ImageVector,
    val accentColor: Color,
    val description: String,
    val isWorkType: Boolean
) {
    fun accessibleTextColor(colors: FlexSemanticColors, isOffice: Boolean = true): Color = when (type) {
        DayType.WORK -> if (isOffice) colors.officeText else colors.homeOfficeText
        DayType.SATURDAY_BONUS -> colors.saturdayBonusText
        DayType.BUSINESS_TRIP -> colors.businessTripText
        DayType.VACATION -> colors.vacationText
        DayType.SPECIAL_VACATION -> colors.specialVacationText
        DayType.FLEX_DAY -> colors.flexDayText
        DayType.SICK_DAY -> colors.sickDayText
        DayType.OVERTIME_DAY -> colors.overtimeDayText
    }

    fun accessibleTextColor(isDark: Boolean, isOffice: Boolean = true): Color =
        accessibleTextColor(if (isDark) DarkFlexColors else LightFlexColors, isOffice)

    companion object {
        val entries: List<DayTypeUi> = listOf(
            DayTypeUi(
                type = DayType.WORK,
                label = "Arbeitstag",
                pickerLabel = "Arbeitstag",
                emoji = "💼",
                icon = Icons.Default.Work,
                accentColor = OfficeColor,
                description = "Regulärer Arbeitstag.",
                isWorkType = true
            ),
            DayTypeUi(
                type = DayType.BUSINESS_TRIP,
                label = "Dienstreise",
                pickerLabel = "Dienstgang / Dienstreise",
                emoji = "✈️",
                icon = Icons.Default.Commute,
                accentColor = BusinessTripColor,
                description = "Dienstgang oder Dienstreise.",
                isWorkType = true
            ),
            DayTypeUi(
                type = DayType.VACATION,
                label = "Urlaub",
                pickerLabel = "Urlaub",
                emoji = "🏖️",
                icon = Icons.Default.BeachAccess,
                accentColor = VacationColor,
                description = "Für diesen Tag ist Urlaub eingetragen.",
                isWorkType = false
            ),
            DayTypeUi(
                type = DayType.SPECIAL_VACATION,
                label = "Sonderurlaub",
                pickerLabel = "Sonderurlaub",
                emoji = "⭐",
                icon = Icons.Default.Star,
                accentColor = SpecialVacationColor,
                description = "Für diesen Tag ist Sonderurlaub eingetragen.",
                isWorkType = false
            ),
            DayTypeUi(
                type = DayType.FLEX_DAY,
                label = "Gleittag",
                pickerLabel = "Gleittag",
                emoji = "☕",
                icon = Icons.Default.Schedule,
                accentColor = FlexDayColor,
                description = "Für diesen Tag ist ein Gleittag eingetragen.",
                isWorkType = false
            ),
            DayTypeUi(
                type = DayType.SATURDAY_BONUS,
                label = "Samstag+",
                pickerLabel = "Samstag+",
                emoji = "📅",
                icon = Icons.Default.Timer,
                accentColor = SaturdayBonusColor,
                description = "Samstagsarbeit mit 50% Überstunden-Bonus.",
                isWorkType = true
            ),
            DayTypeUi(
                type = DayType.SICK_DAY,
                label = "Krank",
                pickerLabel = "Krank",
                emoji = "🩺",
                icon = Icons.Default.LocalHospital,
                accentColor = SickDayColor,
                description = "Für diesen Tag ist ein Kranktag eingetragen.",
                isWorkType = false
            ),
            DayTypeUi(
                type = DayType.OVERTIME_DAY,
                label = "Überstundentag",
                pickerLabel = "Überstunden",
                emoji = "⏰",
                icon = Icons.Default.ArrowDownward,
                accentColor = OvertimeDayColor,
                description = "Für diesen Tag ist ein Überstundentag eingetragen.",
                isWorkType = false
            )
        )

        private val byType: Map<DayType, DayTypeUi> = entries.associateBy { it.type }

        fun of(type: DayType): DayTypeUi = byType.getValue(type)
    }
}

fun DayType.toUi(): DayTypeUi = DayTypeUi.of(this)
