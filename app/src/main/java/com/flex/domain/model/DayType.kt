package com.flex.domain.model

enum class DayType {
    WORK,
    BUSINESS_TRIP,
    VACATION,
    SPECIAL_VACATION,
    FLEX_DAY,
    SATURDAY_BONUS,
    SICK_DAY,
    OVERTIME_DAY;

    /** True for day types where actual work time is recorded (`WORK`, `BUSINESS_TRIP`, `SATURDAY_BONUS`). */
    val isWorkLike: Boolean
        get() = this == WORK || this == BUSINESS_TRIP || this == SATURDAY_BONUS
}
