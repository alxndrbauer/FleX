package com.flex.ui.dashboard.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DashboardQuotaCardTest {

    @Test
    fun `calculateOfficePercentProgress returns 1f instead of NaN when effectiveQuotaPercent is zero`() {
        val progress = calculateOfficePercentProgress(
            officePercent = 0.0,
            effectiveQuotaPercent = 0
        )

        assertThat(progress.isNaN()).isFalse()
        assertThat(progress).isEqualTo(1f)
    }

    @Test
    fun `calculateOfficePercentProgress returns 1f when effectiveQuotaPercent is negative or positive with 0 target`() {
        assertThat(calculateOfficePercentProgress(officePercent = 50.0, effectiveQuotaPercent = 0)).isEqualTo(1f)
        assertThat(calculateOfficePercentProgress(officePercent = 10.0, effectiveQuotaPercent = -5)).isEqualTo(1f)
    }

    @Test
    fun `calculateOfficePercentProgress clamps ratio between 0 and 1 when effectiveQuotaPercent is positive`() {
        assertThat(calculateOfficePercentProgress(officePercent = 20.0, effectiveQuotaPercent = 40)).isEqualTo(0.5f)
        assertThat(calculateOfficePercentProgress(officePercent = 60.0, effectiveQuotaPercent = 40)).isEqualTo(1f)
        assertThat(calculateOfficePercentProgress(officePercent = -10.0, effectiveQuotaPercent = 40)).isEqualTo(0f)
    }

    @Test
    fun `calculateOfficeDaysProgress returns 1f when effectiveQuotaMinDays is zero and clamps otherwise`() {
        assertThat(calculateOfficeDaysProgress(officeDays = 0, effectiveQuotaMinDays = 0)).isEqualTo(1f)
        assertThat(calculateOfficeDaysProgress(officeDays = 4, effectiveQuotaMinDays = 8)).isEqualTo(0.5f)
        assertThat(calculateOfficeDaysProgress(officeDays = 10, effectiveQuotaMinDays = 8)).isEqualTo(1f)
    }
}
