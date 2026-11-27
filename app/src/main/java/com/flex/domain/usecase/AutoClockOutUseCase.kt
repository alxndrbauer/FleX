package com.flex.domain.usecase

import com.flex.domain.repository.PauseStateRepository
import com.flex.domain.repository.WorkDayRepository
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import javax.inject.Inject

class AutoClockOutUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val pauseStateRepository: PauseStateRepository,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    suspend operator fun invoke(): Boolean {
        val wasPaused = pauseStateRepository.isPaused
        if (wasPaused) {
            pauseStateRepository.clearPause()
        }
        val today = LocalDate.now(clock)
        val workDay = workDayRepository.getWorkDay(today).first() ?: return wasPaused
        val runningBlock = workDay.timeBlocks.find { it.endTime == null }
        if (runningBlock != null) {
            val now = LocalTime.now(clock).withSecond(0).withNano(0)
            workDayRepository.saveTimeBlock(runningBlock.copy(endTime = now))
            return true
        }
        return wasPaused
    }
}
