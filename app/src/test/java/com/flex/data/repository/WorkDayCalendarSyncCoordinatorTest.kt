package com.flex.data.repository

import com.flex.BaseUnitTest
import com.flex.calendar.CalendarSyncService
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.entity.TimeBlockEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import com.flex.domain.repository.SettingsRepository
import com.flex.support.TestDates
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mock
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalTime

class WorkDayCalendarSyncCoordinatorTest : BaseUnitTest() {

    @Mock
    private lateinit var workDayDao: WorkDayDao

    @Mock
    private lateinit var timeBlockDao: TimeBlockDao

    @Mock
    private lateinit var calendarSyncService: CalendarSyncService

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    private lateinit var coordinator: WorkDayCalendarSyncCoordinator

    @BeforeEach
    override fun setUp() {
        super.setUp()
        coordinator = WorkDayCalendarSyncCoordinator(
            workDayDao = workDayDao,
            timeBlockDao = timeBlockDao,
            calendarSyncService = calendarSyncService,
            settingsRepository = settingsRepository
        )
    }

    @Test
    fun `syncAfterSaveWorkDay skips sync when calendarSyncEnabled is false`() = runTest {
        whenever(settingsRepository.getSettings()).thenReturn(flowOf(Settings(calendarSyncEnabled = false)))
        val workDay = WorkDay(id = 1L, date = TestDates.MONDAY, location = WorkLocation.OFFICE, dayType = DayType.WORK)

        coordinator.syncAfterSaveWorkDay(workDay)

        verify(calendarSyncService, never()).syncWorkDay(any(), any())
        verify(calendarSyncService, never()).syncVacationGroup(any(), any())
    }

    @Test
    fun `syncAfterSaveWorkDay syncs workDay with loaded blocks for non-vacation day`() = runTest {
        val settings = Settings(calendarSyncEnabled = true)
        whenever(settingsRepository.getSettings()).thenReturn(flowOf(settings))
        whenever(timeBlockDao.getTimeBlocksForDays(listOf(1L))).thenReturn(
            listOf(
                TimeBlockEntity(id = 10L, workDayId = 1L, startTime = "08:00", endTime = "16:00")
            )
        )
        val workDay = WorkDay(id = 1L, date = TestDates.MONDAY, location = WorkLocation.OFFICE, dayType = DayType.WORK)

        coordinator.syncAfterSaveWorkDay(workDay)

        val expected = workDay.copy(
            timeBlocks = listOf(
                TimeBlock(id = 10L, workDayId = 1L, startTime = LocalTime.of(8, 0), endTime = LocalTime.of(16, 0))
            )
        )
        verify(calendarSyncService).syncWorkDay(eq(expected), eq(settings))
    }

    @Test
    fun `syncAfterTimeBlockChange reloads parent workDay and blocks`() = runTest {
        val settings = Settings(calendarSyncEnabled = true)
        whenever(settingsRepository.getSettings()).thenReturn(flowOf(settings))
        whenever(workDayDao.getWorkDayById(1L)).thenReturn(
            WorkDayEntity(
                id = 1L,
                date = TestDates.MONDAY.toString(),
                location = WorkLocation.OFFICE.name,
                dayType = DayType.WORK.name
            )
        )
        whenever(timeBlockDao.getTimeBlocksForDays(listOf(1L))).thenReturn(emptyList())

        coordinator.syncAfterTimeBlockChange(1L)

        verify(calendarSyncService).syncWorkDay(any(), eq(settings))
    }
}
