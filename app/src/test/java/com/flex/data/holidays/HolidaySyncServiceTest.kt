package com.flex.data.holidays

import com.flex.domain.model.FederalState
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.Settings
import com.flex.domain.repository.HolidayRepository
import com.flex.domain.repository.SettingsRepository
import com.flex.support.TestDates
import com.flex.support.fixedClock
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.LocalDate

class HolidaySyncServiceTest {

    @AfterEach
    fun tearDown() {
        PublicHolidays.clearCache()
    }

    @Test
    fun `syncForCurrentAndNextYear uses injected clock year`() = runTest {
        val holidayRepository = mockk<HolidayRepository>()
        val settingsRepository = mockk<SettingsRepository>()
        val clock = fixedClock(date = TestDates.FRIDAY) // 2026-10-16

        every { settingsRepository.getSettings() } returns flowOf(
            Settings(federalState = FederalState.HAMBURG)
        )
        coEvery { holidayRepository.getHolidays(2026, FederalState.HAMBURG) } returns
            mapOf(LocalDate.of(2026, 5, 1) to "Tag der Arbeit")
        coEvery { holidayRepository.getHolidays(2027, FederalState.HAMBURG) } returns
            mapOf(LocalDate.of(2027, 5, 1) to "Tag der Arbeit")

        val service = HolidaySyncService(
            holidayRepository = holidayRepository,
            settingsRepository = settingsRepository,
            clock = clock
        )

        service.syncForCurrentAndNextYear()

        coVerify(exactly = 1) { holidayRepository.getHolidays(2026, FederalState.HAMBURG) }
        coVerify(exactly = 1) { holidayRepository.getHolidays(2027, FederalState.HAMBURG) }
    }
}
