package com.flex.domain.usecase

import com.flex.domain.events.DataChangeEvent
import com.flex.domain.events.DataChangeEventBus
import com.flex.domain.repository.WorkDayRepository
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject

class AutoBookPlannedDaysUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val dataChangeEventBus: DataChangeEventBus,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend operator fun invoke(upToDate: LocalDate = LocalDate.now(clock)): Int {
        val count = workDayRepository.confirmPlannedDaysUpTo(upToDate)
        if (count > 0) {
            dataChangeEventBus.emit(DataChangeEvent.WorkDayChanged)
        }
        return count
    }
}
