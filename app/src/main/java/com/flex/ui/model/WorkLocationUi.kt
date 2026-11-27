package com.flex.ui.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Home
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.flex.domain.model.WorkLocation
import com.flex.ui.theme.DarkFlexColors
import com.flex.ui.theme.FlexSemanticColors
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.LightFlexColors
import com.flex.ui.theme.OfficeColor

/**
 * Single source of truth for [WorkLocation] UI metadata (labels, emojis, icons, colors).
 */
data class WorkLocationUi(
    val location: WorkLocation,
    val label: String,
    val shortLabel: String,
    val emoji: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    fun accessibleTextColor(colors: FlexSemanticColors): Color = when (location) {
        WorkLocation.OFFICE -> colors.officeText
        WorkLocation.HOME_OFFICE -> colors.homeOfficeText
    }

    fun accessibleTextColor(isDark: Boolean): Color =
        accessibleTextColor(if (isDark) DarkFlexColors else LightFlexColors)

    companion object {
        val OFFICE = WorkLocationUi(
            location = WorkLocation.OFFICE,
            label = "Büro",
            shortLabel = "Büro",
            emoji = "🏢",
            icon = Icons.Default.Business,
            accentColor = OfficeColor
        )
        val HOME_OFFICE = WorkLocationUi(
            location = WorkLocation.HOME_OFFICE,
            label = "Homeoffice",
            shortLabel = "HO",
            emoji = "🏠",
            icon = Icons.Default.Home,
            accentColor = HomeOfficeColor
        )

        fun of(location: WorkLocation): WorkLocationUi = when (location) {
            WorkLocation.OFFICE -> OFFICE
            WorkLocation.HOME_OFFICE -> HOME_OFFICE
        }
    }
}

fun WorkLocation.toUi(): WorkLocationUi = WorkLocationUi.of(this)
