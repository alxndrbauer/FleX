package com.flex.ui.dashboard.components

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class SpecialVacationDialogsTest {

    @Test
    fun `special vacation texts use dynamic specialDays instead of hardcoded 5`() {
        val statusText = specialVacationPaidOutStatusText(specialDays = 3, selectedYear = 2026)
        val buttonText = specialVacationPayoutButtonText(specialDays = 3)
        val payoutWithPlanned = specialVacationPayoutDialogText(
            specialDays = 3,
            selectedYear = 2026,
            plannedSpecialDays = 2
        )
        val payoutWithoutPlanned = specialVacationPayoutDialogText(
            specialDays = 3,
            selectedYear = 2026,
            plannedSpecialDays = 0
        )
        val revertText = specialVacationRevertDialogText(specialDays = 3, selectedYear = 2026)

        assertThat(statusText).contains("3")
        assertThat(statusText).doesNotContain("5")

        assertThat(buttonText).contains("3")
        assertThat(buttonText).doesNotContain("5")

        assertThat(payoutWithPlanned).contains("3")
        assertThat(payoutWithPlanned).doesNotContain("5")

        assertThat(payoutWithoutPlanned).contains("3")
        assertThat(payoutWithoutPlanned).doesNotContain("5")

        assertThat(revertText).contains("3")
        assertThat(revertText).doesNotContain("5")
    }
}
