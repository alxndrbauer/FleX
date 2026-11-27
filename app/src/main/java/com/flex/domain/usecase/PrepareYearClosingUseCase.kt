package com.flex.domain.usecase

import com.flex.domain.model.DayType
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkTimeRule
import com.flex.domain.model.YearClosing
import java.time.Clock
import javax.inject.Inject

data class YearClosingPreview(
    val sourceYear: Int,
    val targetYear: Int,
    val usedVacationDays: Int,
    val remainingVacationDays: Int,
    val currentAnnualVacationDays: Int,
    val flextimeMinutes: Long,
    val overtimeMinutes: Long
)

data class PreparedYearClosing(
    val closing: YearClosing,
    val newSettings: Settings
)

class PrepareYearClosingUseCase @Inject constructor(
    private val calculateFlextime: CalculateFlextimeUseCase,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    fun preview(
        workDays: List<WorkDay>,
        settings: Settings,
        workTimeRules: List<WorkTimeRule>
    ): YearClosingPreview {
        val actualDays = workDays.filter { !it.isPlanned }
        val usedVacation = actualDays.count { it.dayType == DayType.VACATION }
        val remaining = maxOf(
            0,
            settings.annualVacationDays + settings.carryOverVacationDays - usedVacation
        )
        val balance = calculateFlextime(actualDays, settings, null, workTimeRules)
        return YearClosingPreview(
            sourceYear = settings.settingsYear,
            targetYear = settings.settingsYear + 1,
            usedVacationDays = usedVacation,
            remainingVacationDays = remaining,
            currentAnnualVacationDays = settings.annualVacationDays,
            flextimeMinutes = balance.totalMinutes,
            overtimeMinutes = balance.overtimeMinutes
        )
    }

    fun prepare(
        workDays: List<WorkDay>,
        settings: Settings,
        workTimeRules: List<WorkTimeRule>,
        carryOverDays: Int,
        annualDays: Int
    ): PreparedYearClosing {
        val preview = preview(workDays, settings, workTimeRules)
        val endFlex = preview.flextimeMinutes.toInt()
        val endOvertime = preview.overtimeMinutes.toInt()

        val closing = YearClosing(
            year = settings.settingsYear,
            annualVacationDays = settings.annualVacationDays,
            carryOverVacationDays = settings.carryOverVacationDays,
            specialVacationDays = settings.specialVacationDays,
            specialVacationPaidOut = settings.specialVacationPaidOut,
            startFlextimeMinutes = settings.initialFlextimeMinutes,
            startOvertimeMinutes = settings.initialOvertimeMinutes,
            endFlextimeMinutes = endFlex,
            endOvertimeMinutes = endOvertime,
            usedVacationDays = preview.usedVacationDays,
            carryOverToNextYearManual = carryOverDays != preview.remainingVacationDays,
            closedAt = clock.millis()
        )
        val newSettings = settings.copy(
            settingsYear = settings.settingsYear + 1,
            carryOverVacationDays = carryOverDays,
            annualVacationDays = annualDays,
            specialVacationDays = 0,
            specialVacationPaidOut = false,
            initialFlextimeMinutes = endFlex,
            initialOvertimeMinutes = endOvertime
        )
        return PreparedYearClosing(closing = closing, newSettings = newSettings)
    }
}
