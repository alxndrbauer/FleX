package com.flex.domain.repository

import com.flex.domain.model.AutoClockInPlannedDaySnapshot

interface AutoClockStateRepository {
    var lastAutoTimeBlockId: Long
    var lastAutoClockInPlannedDaySnapshot: AutoClockInPlannedDaySnapshot?
}
