package com.flex.ui.dashboard.components

import com.flex.ui.dashboard.VacationInfo
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class AnnualVacationCardTest {

    @Test
    fun `calculateAnnualVacationProgress clamps to 1f when used and planned exceed available`() {
        val info = VacationInfo(
            annualDays = 30,
            carryOverDays = 0,
            usedVacationDays = 25,
            plannedVacationDays = 10
        )

        assertThat(calculateAnnualVacationProgress(info)).isEqualTo(1f)
    }

    @Test
    fun `calculateAnnualVacationProgress returns 0f when totalAvailable is zero`() {
        val info = VacationInfo(
            annualDays = 0,
            carryOverDays = 0,
            usedVacationDays = 2,
            plannedVacationDays = 0
        )

        assertThat(calculateAnnualVacationProgress(info)).isEqualTo(0f)
    }

    @Test
    fun `calculateAnnualVacationProgress computes expected fraction within bounds`() {
        val info = VacationInfo(
            annualDays = 30,
            carryOverDays = 5,
            usedVacationDays = 7,
            plannedVacationDays = 0
        )

        assertThat(calculateAnnualVacationProgress(info)).isWithin(0.0001f).of(0.2f)
    }
}
