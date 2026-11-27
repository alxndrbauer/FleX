package com.flex.domain.usecase

import com.flex.domain.model.Settings
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class CheckSpecialVacationEligibilityUseCaseTest {

    private val useCase = CheckSpecialVacationEligibilityUseCase()

    @Test
    fun `allows special vacation up to October 31 when not paid out`() {
        val settings = Settings(settingsYear = 2026, specialVacationPaidOut = false)

        assertThat(useCase.isBlocked(LocalDate.of(2026, 10, 31), settings)).isFalse()
        assertThat(useCase.isEligible(LocalDate.of(2026, 10, 31), settings)).isTrue()
    }

    @Test
    fun `blocks special vacation starting November 1 regardless of payout flag`() {
        val settings = Settings(settingsYear = 2026, specialVacationPaidOut = false)

        assertThat(useCase.isBlocked(LocalDate.of(2026, 11, 1), settings)).isTrue()
        assertThat(useCase.isBlocked(LocalDate.of(2026, 12, 31), settings)).isTrue()
        assertThat(useCase.isEligible(LocalDate.of(2026, 11, 1), settings)).isFalse()
    }

    @Test
    fun `blocks special vacation when paid out in same settingsYear`() {
        val settings = Settings(settingsYear = 2026, specialVacationPaidOut = true)

        assertThat(useCase.isBlocked(LocalDate.of(2026, 5, 10), settings)).isTrue()
        // Different year: settings.specialVacationPaidOut for 2026 does not block 2027
        assertThat(useCase.isBlocked(LocalDate.of(2027, 5, 10), settings)).isFalse()
    }

    @Test
    fun `boolean overload checks paidOut flag and October 31 cutoff`() {
        assertThat(useCase.isBlocked(LocalDate.of(2026, 10, 31), isSpecialVacationPaidOut = false)).isFalse()
        assertThat(useCase.isBlocked(LocalDate.of(2026, 10, 31), isSpecialVacationPaidOut = true)).isTrue()
        assertThat(useCase.isBlocked(LocalDate.of(2026, 11, 1), isSpecialVacationPaidOut = false)).isTrue()
    }
}
