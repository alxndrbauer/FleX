package com.flex.domain.usecase

import com.flex.domain.model.Settings
import java.time.LocalDate
import javax.inject.Inject

/**
 * Unifies the special-vacation eligibility rule: special vacation is blocked when it was
 * already paid out for that year or when [date] is after October 31 of its year.
 */
class CheckSpecialVacationEligibilityUseCase @Inject constructor() {

    fun isBlocked(date: LocalDate, settings: Settings): Boolean {
        val isPaidOut = settings.specialVacationPaidOut && settings.settingsYear == date.year
        val isAfterOct31 = date.isAfter(LocalDate.of(date.year, 10, 31))
        return isPaidOut || isAfterOct31
    }

    fun isBlocked(date: LocalDate, isSpecialVacationPaidOut: Boolean): Boolean =
        isSpecialVacationPaidOut || date.isAfter(LocalDate.of(date.year, 10, 31))

    fun isEligible(date: LocalDate, settings: Settings): Boolean = !isBlocked(date, settings)
}
