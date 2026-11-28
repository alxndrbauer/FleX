package com.flex.notification

import com.flex.data.local.PausePreferences
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.verifyOrder
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

class WorkTimerServiceHelperTest {

    @Test
    fun prepareStartCommandPauseState_clearsStalePauseBeforeReadingState() {
        val pausePrefs = mockk<PausePreferences>()
        var cleared = false
        every { pausePrefs.clearIfStale() } answers {
            cleared = true
            true
        }
        every { pausePrefs.isPaused } answers { !cleared }
        every { pausePrefs.pauseStartTime } answers { if (cleared) 0L else 123_456L }

        val state = prepareStartCommandPauseState(pausePrefs)

        verifyOrder {
            pausePrefs.clearIfStale()
            pausePrefs.isPaused
            pausePrefs.pauseStartTime
        }
        assertThat(state.isPaused).isFalse()
        assertThat(state.pauseStartTime).isEqualTo(0L)
    }

    @Test
    fun refreshDateAndPauseState_updatesDateAndClearsStalePauseOnDayChange() {
        val currentDate = MutableStateFlow<LocalDate>(TestDates.THURSDAY)
        val pausePrefs = mockk<PausePreferences>()
        var cleared = false
        every { pausePrefs.clearIfStale() } answers {
            cleared = true
            true
        }

        refreshDateAndPauseState(
            clock = fixedClock(date = TestDates.FRIDAY, time = LocalTime.of(0, 1)),
            currentDate = currentDate,
            pausePreferences = pausePrefs
        )

        assertThat(currentDate.value).isEqualTo(TestDates.FRIDAY)
        assertThat(cleared).isTrue()
    }

    @Test
    fun resolveTimerCollectAction_clearsStalePauseAndStopsServiceWhenNoRunningBlock() {
        val pausePrefs = mockk<PausePreferences>()
        var cleared = false
        every { pausePrefs.clearIfStale() } answers {
            cleared = true
            true
        }
        every { pausePrefs.isPaused } answers { !cleared }

        val action = resolveTimerCollectAction(
            workDay = null,
            pausePreferences = pausePrefs,
            calculateDayWorkTime = CalculateDayWorkTimeUseCase()
        )

        assertThat(action).isEqualTo(TimerCollectAction.StopService)
    }

    @Test
    fun resolveTimerCollectAction_pausedBusinessTripUsesExactNetMinutesAndDienstreiseFlag() {
        val pausePrefs = mockk<PausePreferences>()
        every { pausePrefs.clearIfStale() } returns false
        every { pausePrefs.isPaused } returns true

        val workDay = WorkDay(
            id = 1L,
            date = TestDates.FRIDAY,
            location = WorkLocation.OFFICE,
            dayType = DayType.BUSINESS_TRIP,
            timeBlocks = listOf(
                TimeBlock(
                    id = 10L,
                    workDayId = 1L,
                    startTime = LocalTime.of(8, 2),
                    endTime = LocalTime.of(19, 0),
                    location = WorkLocation.OFFICE
                )
            )
        )

        val action = resolveTimerCollectAction(
            workDay = workDay,
            pausePreferences = pausePrefs,
            calculateDayWorkTime = CalculateDayWorkTimeUseCase()
        )

        assertThat(action).isEqualTo(
            TimerCollectAction.Paused(
                netMinutes = 613L,
                location = WorkLocation.OFFICE,
                isBusinessTrip = true
            )
        )
    }
}
