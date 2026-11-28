package com.flex.tile

import com.flex.automation.WorkSessionCoordinator
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.WorkDayRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import java.time.LocalDate
import java.time.LocalTime

class QuickSettingsTileServiceTest {

    private val calculateDayWorkTime = CalculateDayWorkTimeUseCase()

    @Test
    fun resolveTilePresentation_businessTripUsesExactMinutesAndDienstreiseLabel() {
        val workDay = WorkDay(
            id = 1L,
            date = TestDates.FRIDAY,
            location = WorkLocation.OFFICE,
            dayType = DayType.BUSINESS_TRIP,
            timeBlocks = listOf(
                TimeBlock(
                    id = 1L,
                    workDayId = 1L,
                    startTime = LocalTime.of(8, 2),
                    endTime = null,
                    location = WorkLocation.OFFICE
                )
            )
        )

        val presentation = resolveTilePresentation(
            workDay = workDay,
            isPaused = false,
            today = TestDates.FRIDAY,
            now = LocalTime.of(19, 0),
            calculateDayWorkTime = calculateDayWorkTime
        )

        assertThat(presentation.isActive).isTrue()
        assertThat(presentation.subtitle).isEqualTo("10:13 h · Dienstreise")
    }

    @Test
    fun resolveTilePresentation_homeOfficeShowsHomeOfficeLabel() {
        val workDay = WorkDay(
            id = 2L,
            date = TestDates.FRIDAY,
            location = WorkLocation.HOME_OFFICE,
            dayType = DayType.WORK,
            timeBlocks = listOf(
                TimeBlock(
                    id = 2L,
                    workDayId = 2L,
                    startTime = LocalTime.of(8, 0),
                    endTime = null,
                    location = WorkLocation.HOME_OFFICE
                )
            )
        )

        val presentation = resolveTilePresentation(
            workDay = workDay,
            isPaused = false,
            today = TestDates.FRIDAY,
            now = LocalTime.of(10, 0),
            calculateDayWorkTime = calculateDayWorkTime
        )

        assertThat(presentation.isActive).isTrue()
        assertThat(presentation.subtitle).endsWith("· Home-Office")
    }

    @Test
    fun resolveTilePresentation_pausedShowsInPause() {
        val presentation = resolveTilePresentation(
            workDay = null,
            isPaused = true,
            today = TestDates.FRIDAY,
            now = LocalTime.of(12, 0),
            calculateDayWorkTime = calculateDayWorkTime
        )

        assertThat(presentation.isActive).isFalse()
        assertThat(presentation.subtitle).isEqualTo("In Pause")
    }

    @Test
    fun resolveTilePresentation_publicHolidayShowsFeiertag() {
        val holiday = LocalDate.of(2026, 12, 25)
        val presentation = resolveTilePresentation(
            workDay = null,
            isPaused = false,
            today = holiday,
            now = LocalTime.of(10, 0),
            calculateDayWorkTime = calculateDayWorkTime
        )

        assertThat(presentation.isActive).isFalse()
        assertThat(presentation.subtitle).isEqualTo("Feiertag")
    }

    @Test
    fun resolveTilePresentation_clockedOutWorkdayShowsAusgestempelt() {
        val presentation = resolveTilePresentation(
            workDay = null,
            isPaused = false,
            today = TestDates.FRIDAY,
            now = LocalTime.of(10, 0),
            calculateDayWorkTime = calculateDayWorkTime
        )

        assertThat(presentation.isActive).isFalse()
        assertThat(presentation.subtitle).isEqualTo("Ausgestempelt")
    }

    @Test
    fun observeTileWorkDay_collectsSingleSubscriptionWithoutDuplicateRead() = runTest {
        val workDayRepository = mockk<WorkDayRepository>()
        val workDay = WorkDay(date = TestDates.FRIDAY, location = WorkLocation.OFFICE)
        every { workDayRepository.getWorkDay(TestDates.FRIDAY) } returns flowOf(workDay)

        val emissions = mutableListOf<WorkDay?>()
        observeTileWorkDay(workDayRepository, TestDates.FRIDAY) { emissions.add(it) }

        verify(exactly = 1) { workDayRepository.getWorkDay(TestDates.FRIDAY) }
        assertThat(emissions).containsExactly(workDay)
    }

    @Test
    fun handleTileClick_onHolidayTriggersHolidayBlockedFeedbackWithoutClockOut() = runTest {
        val holiday = LocalDate.of(2026, 12, 25)
        val workDayRepository = mockk<WorkDayRepository>()
        val coordinator = mockk<WorkSessionCoordinator>()
        every { workDayRepository.getWorkDay(holiday) } returns flowOf(null)
        coEvery { coordinator.clockIn() } returns false

        var holidayFeedbackShown = false
        var updatedWorkDay: WorkDay? = WorkDay(date = holiday, location = WorkLocation.OFFICE)

        handleTileClick(
            today = holiday,
            workDayRepository = workDayRepository,
            workSessionCoordinator = coordinator,
            onHolidayBlocked = { holidayFeedbackShown = true },
            onUpdatedWorkDay = { updatedWorkDay = it }
        )

        coVerify(exactly = 1) { coordinator.clockIn() }
        coVerify(exactly = 0) { coordinator.clockOut() }
        assertThat(holidayFeedbackShown).isTrue()
        assertThat(updatedWorkDay).isNull()
    }
}
