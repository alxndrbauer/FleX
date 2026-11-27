package com.flex.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class DayTypeTest {

    @Test
    fun `isWorkLike is true only for WORK, BUSINESS_TRIP, and SATURDAY_BONUS`() {
        assertThat(DayType.WORK.isWorkLike).isTrue()
        assertThat(DayType.BUSINESS_TRIP.isWorkLike).isTrue()
        assertThat(DayType.SATURDAY_BONUS.isWorkLike).isTrue()

        assertThat(DayType.VACATION.isWorkLike).isFalse()
        assertThat(DayType.SPECIAL_VACATION.isWorkLike).isFalse()
        assertThat(DayType.FLEX_DAY.isWorkLike).isFalse()
        assertThat(DayType.SICK_DAY.isWorkLike).isFalse()
        assertThat(DayType.OVERTIME_DAY.isWorkLike).isFalse()
    }
}
