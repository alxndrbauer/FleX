package com.flex.data.repository

import com.flex.BaseUnitTest
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.domain.model.Settings
import com.flex.domain.model.YearClosing
import com.flex.domain.repository.SettingsRepository
import com.flex.domain.usecase.CalculateDayWorkTimeUseCase
import com.flex.domain.usecase.CalculateFlextimeUseCase
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.Mock
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class YearClosingCascadeHelperTest : BaseUnitTest() {

    @Mock
    private lateinit var workDayDao: WorkDayDao

    @Mock
    private lateinit var timeBlockDao: TimeBlockDao

    @Mock
    private lateinit var settingsRepository: SettingsRepository

    private lateinit var helper: YearClosingCascadeHelper

    @BeforeEach
    override fun setUp() {
        super.setUp()
        helper = YearClosingCascadeHelper(
            workDayDao = workDayDao,
            timeBlockDao = timeBlockDao,
            settingsRepository = settingsRepository,
            calculateFlextime = CalculateFlextimeUseCase(CalculateDayWorkTimeUseCase())
        )
    }

    @Test
    fun `cascadeIfNeeded does nothing when affectedYear is at or after settingsYear`() = runTest {
        whenever(settingsRepository.getSettingsSync()).thenReturn(Settings(settingsYear = 2026))

        helper.cascadeIfNeeded(2026)

        verify(settingsRepository, never()).saveYearClosing(any())
        verify(settingsRepository, never()).saveSettings(any())
    }

    @Test
    fun `cascadeIfNeeded recalculates closed year and updates settings`() = runTest {
        val settings = Settings(
            settingsYear = 2026,
            annualVacationDays = 30,
            carryOverVacationDays = 5,
            initialFlextimeMinutes = 0,
            initialOvertimeMinutes = 0
        )
        val closing2025 = YearClosing(
            year = 2025,
            annualVacationDays = 30,
            carryOverVacationDays = 2,
            specialVacationDays = 0,
            specialVacationPaidOut = false,
            startFlextimeMinutes = 60,
            startOvertimeMinutes = 30,
            endFlextimeMinutes = 0,
            endOvertimeMinutes = 0,
            usedVacationDays = 0
        )
        whenever(settingsRepository.getSettingsSync()).thenReturn(settings)
        whenever(settingsRepository.getYearClosingsSync()).thenReturn(listOf(closing2025))
        whenever(settingsRepository.getWorkTimeRulesSync()).thenReturn(emptyList())
        whenever(workDayDao.getWorkDaysBetweenSync("2025-01-01", "2025-12-31")).thenReturn(emptyList())

        helper.cascadeIfNeeded(2025)

        val closingCaptor = argumentCaptor<YearClosing>()
        verify(settingsRepository).saveYearClosing(closingCaptor.capture())
        assertThat(closingCaptor.firstValue).isEqualTo(
            closing2025.copy(
                endFlextimeMinutes = 60,
                endOvertimeMinutes = 30,
                usedVacationDays = 0
            )
        )

        val settingsCaptor = argumentCaptor<Settings>()
        verify(settingsRepository).saveSettings(settingsCaptor.capture())
        assertThat(settingsCaptor.firstValue).isEqualTo(
            settings.copy(
                initialFlextimeMinutes = 60,
                initialOvertimeMinutes = 30,
                carryOverVacationDays = 32
            )
        )
    }
}
