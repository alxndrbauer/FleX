package com.flex.domain.usecase

import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.YearClosing
import com.flex.domain.repository.WorkDayRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import javax.inject.Inject

data class YearContext(
    val effectiveSettings: Settings,
    val flextimeWorkDays: List<WorkDay>,
    val targetYearDays: List<WorkDay>
)

/**
 * Encapsulates observing the target year's work days together with any extra prior/future
 * unclosed years required by [YearContextResolver].
 */
class ObserveYearContextUseCase @Inject constructor(
    private val workDayRepository: WorkDayRepository,
    private val yearContextResolver: YearContextResolver
) {

    fun extraYearsWorkDaysFlow(
        targetYear: Int,
        settings: Settings,
        closingsByYear: Map<Int, YearClosing>
    ): Flow<List<WorkDay>> = when {
        targetYear > settings.settingsYear -> {
            if (targetYear == settings.settingsYear + 1) {
                runCatching { workDayRepository.getWorkDaysForYear(settings.settingsYear) }.getOrNull()
                    ?: flowOf(emptyList())
            } else {
                runCatching {
                    workDayRepository.getWorkDaysInRange(
                        LocalDate.of(settings.settingsYear, 1, 1),
                        LocalDate.of(targetYear - 1, 12, 31)
                    )
                }.getOrNull() ?: flowOf(emptyList())
            }
        }
        targetYear < settings.settingsYear && closingsByYear[targetYear] == null -> {
            val anchorYear = closingsByYear.keys
                .filter { it > targetYear && it < settings.settingsYear }
                .minOrNull() ?: settings.settingsYear
            if (anchorYear > targetYear + 1) {
                runCatching {
                    workDayRepository.getWorkDaysInRange(
                        LocalDate.of(targetYear + 1, 1, 1),
                        LocalDate.of(anchorYear - 1, 12, 31)
                    )
                }.getOrNull() ?: flowOf(emptyList())
            } else {
                flowOf(emptyList())
            }
        }
        else -> flowOf(emptyList())
    }

    /**
     * Observes [YearContext] with `(effectiveSettings, flextimeWorkDays)` prepared for
     * [CalculateFlextimeUseCase] via [YearContextResolver.buildFlextimeInputForYear].
     */
    fun observeForFlextime(
        targetYear: Int,
        settings: Settings,
        closingsByYear: Map<Int, YearClosing>,
        workTimeRules: List<WorkTimeRule>
    ): Flow<YearContext> = combine(
        workDayRepository.getWorkDaysForYear(targetYear),
        extraYearsWorkDaysFlow(targetYear, settings, closingsByYear)
    ) { targetYearDays, extraDays ->
        val extraByYear = extraDays.groupBy { it.date.year }
        val (effectiveSettings, flextimeDays) = yearContextResolver.buildFlextimeInputForYear(
            targetYear = targetYear,
            settings = settings,
            closingsByYear = closingsByYear,
            targetYearWorkDays = targetYearDays,
            otherYearsWorkDaysLookup = { y -> extraByYear[y].orEmpty() },
            workTimeRules = workTimeRules
        )
        YearContext(
            effectiveSettings = effectiveSettings,
            flextimeWorkDays = flextimeDays,
            targetYearDays = targetYearDays
        )
    }

    /**
     * Observes [YearContext] with `effectiveSettings` resolved via [YearContextResolver.resolveSettingsForYear]
     * (with [includeForwardBalances] enabled by default for Dashboard/Analytics).
     */
    fun observeResolvedSettings(
        targetYear: Int,
        settings: Settings,
        closingsByYear: Map<Int, YearClosing>,
        workTimeRules: List<WorkTimeRule>,
        includeForwardBalances: Boolean = true
    ): Flow<YearContext> = combine(
        workDayRepository.getWorkDaysForYear(targetYear),
        extraYearsWorkDaysFlow(targetYear, settings, closingsByYear)
    ) { targetYearDays, extraDays ->
        val extraByYear = extraDays.groupBy { it.date.year }
        val effectiveSettings = yearContextResolver.resolveSettingsForYear(
            targetYear = targetYear,
            settings = settings,
            closingsByYear = closingsByYear,
            workDaysLookup = { y -> if (y == targetYear) targetYearDays else extraByYear[y].orEmpty() },
            workTimeRules = workTimeRules,
            includeForwardBalances = includeForwardBalances
        )
        YearContext(
            effectiveSettings = effectiveSettings,
            flextimeWorkDays = targetYearDays,
            targetYearDays = targetYearDays
        )
    }
}
