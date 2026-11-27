package com.flex.ui.model

import com.flex.domain.model.DayType
import com.flex.domain.model.WorkLocation
import com.flex.ui.theme.DarkFlexColors
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.LightFlexColors
import com.flex.ui.theme.OfficeColor
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DayTypeUiTest {

    @Test
    fun `every DayType has a unique entry with non-blank metadata`() {
        assertThat(DayTypeUi.entries.map { it.type }).containsExactlyElementsIn(DayType.entries)
        DayType.entries.forEach { type ->
            val ui = type.toUi()
            assertThat(ui.label).isNotEmpty()
            assertThat(ui.pickerLabel).isNotEmpty()
            assertThat(ui.emoji).isNotEmpty()
            assertThat(ui.description).isNotEmpty()
        }
    }

    @Test
    fun `work types vs non-work types are classified accurately`() {
        assertThat(DayType.WORK.toUi().isWorkType).isTrue()
        assertThat(DayType.SATURDAY_BONUS.toUi().isWorkType).isTrue()
        assertThat(DayType.BUSINESS_TRIP.toUi().isWorkType).isTrue()

        assertThat(DayType.VACATION.toUi().isWorkType).isFalse()
        assertThat(DayType.SPECIAL_VACATION.toUi().isWorkType).isFalse()
        assertThat(DayType.FLEX_DAY.toUi().isWorkType).isFalse()
        assertThat(DayType.SICK_DAY.toUi().isWorkType).isFalse()
        assertThat(DayType.OVERTIME_DAY.toUi().isWorkType).isFalse()
    }

    @Test
    fun `accessibleTextColor delegates to LightFlexColors and DarkFlexColors`() {
        assertThat(DayType.WORK.toUi().accessibleTextColor(isDark = false, isOffice = true))
            .isEqualTo(LightFlexColors.officeText)
        assertThat(DayType.WORK.toUi().accessibleTextColor(isDark = false, isOffice = false))
            .isEqualTo(LightFlexColors.homeOfficeText)
        assertThat(DayType.WORK.toUi().accessibleTextColor(isDark = true, isOffice = true))
            .isEqualTo(DarkFlexColors.officeText)
        assertThat(DayType.VACATION.toUi().accessibleTextColor(isDark = true))
            .isEqualTo(DarkFlexColors.vacationText)
    }

    @Test
    fun `WorkLocationUi provides consistent labels, icons, and colors`() {
        val office = WorkLocation.OFFICE.toUi()
        val ho = WorkLocation.HOME_OFFICE.toUi()

        assertThat(office.label).isEqualTo("Büro")
        assertThat(office.shortLabel).isEqualTo("Büro")
        assertThat(office.emoji).isEqualTo("🏢")
        assertThat(office.accentColor).isEqualTo(OfficeColor)
        assertThat(office.accessibleTextColor(LightFlexColors)).isEqualTo(LightFlexColors.officeText)

        assertThat(ho.label).isEqualTo("Homeoffice")
        assertThat(ho.shortLabel).isEqualTo("HO")
        assertThat(ho.emoji).isEqualTo("🏠")
        assertThat(ho.accentColor).isEqualTo(HomeOfficeColor)
        assertThat(ho.accessibleTextColor(DarkFlexColors)).isEqualTo(DarkFlexColors.homeOfficeText)
    }
}
