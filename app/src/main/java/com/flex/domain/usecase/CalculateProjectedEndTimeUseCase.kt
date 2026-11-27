package com.flex.domain.usecase

import com.flex.domain.model.BreakPolicy
import com.flex.domain.model.ProjectedEndTime
import com.flex.domain.model.TimeBlock
import java.time.Clock
import java.time.Duration
import java.time.LocalTime
import javax.inject.Inject

class CalculateProjectedEndTimeUseCase @Inject constructor(
    private val calculateDayWorkTime: CalculateDayWorkTimeUseCase,
    private val clock: Clock = Clock.systemDefaultZone()
) {
    constructor() : this(CalculateDayWorkTimeUseCase(), Clock.systemDefaultZone())

    companion object {
        const val THRESHOLD_6H = BreakPolicy.THRESHOLD_6H_MINUTES
        const val THRESHOLD_9H = BreakPolicy.THRESHOLD_9H_MINUTES
        const val BREAK_30_MIN = BreakPolicy.BREAK_30_MINUTES
        const val BREAK_45_MIN = BreakPolicy.BREAK_45_MINUTES
    }

    operator fun invoke(
        timeBlocks: List<TimeBlock>,
        dailyTargetMinutes: Int,
        now: LocalTime = LocalTime.now(clock),
        isBusinessTrip: Boolean = false
    ): ProjectedEndTime? {
        if (dailyTargetMinutes <= 0) return null

        val sorted = timeBlocks.sortedBy { it.startTime }
        val runningBlockIndex = sorted.indexOfLast { it.endTime == null }
        if (runningBlockIndex == -1) return null
        val runningBlock = sorted[runningBlockIndex]

        val resolved = sorted.map {
            if (it.endTime == null) it.copy(endTime = now) else it
        }

        val workTimeResult = calculateDayWorkTime(resolved, isBusinessTrip)
        val remainingNetMinutes = dailyTargetMinutes.toLong() - workTimeResult.netMinutes
        if (remainingNetMinutes <= 0L) return null

        val requiredBreakMinutes: Long = when {
            dailyTargetMinutes > THRESHOLD_9H -> BREAK_45_MIN
            dailyTargetMinutes > THRESHOLD_6H -> BREAK_30_MIN
            else -> 0L
        }

        var completedGrossMinutes = 0L
        for (i in 0 until runningBlockIndex) {
            val b = sorted[i]
            val start = if (i == 0 && !isBusinessTrip) CalculateDayWorkTimeUseCase.roundDownTo5Min(b.startTime) else b.startTime
            val end = b.endTime ?: continue
            val dur = Duration.between(start, end).toMinutes()
            if (dur > 0) completedGrossMinutes += dur
        }

        val takenBreakMinutes = BreakPolicy.calculateGapMinutes(sorted, untilIndex = runningBlockIndex)

        val additionalBreakToDeduct = maxOf(0L, requiredBreakMinutes - takenBreakMinutes)
        val totalGrossNeeded = dailyTargetMinutes + additionalBreakToDeduct
        val remainingRunningGross = totalGrossNeeded - completedGrossMinutes

        if (remainingRunningGross <= 0L) return null

        val runningStart = if (runningBlockIndex == 0 && !isBusinessTrip) {
            CalculateDayWorkTimeUseCase.roundDownTo5Min(runningBlock.startTime)
        } else {
            runningBlock.startTime
        }

        val projectedEndTime = runningStart.plusMinutes(remainingRunningGross)

        // The pending break is whatever statutory break has NOT YET been applied
        // (neither via taken real breaks/gaps nor via automatic ArbZG deduction)
        val effectiveAppliedBreak = maxOf(takenBreakMinutes, workTimeResult.breakMinutes)
        val pendingBreakMinutes = maxOf(0L, requiredBreakMinutes - effectiveAppliedBreak)
        val projectedEndTimeWithoutBreak = projectedEndTime.minusMinutes(pendingBreakMinutes)

        return ProjectedEndTime(
            projectedEndTime = projectedEndTime,
            projectedEndTimeWithoutBreak = projectedEndTimeWithoutBreak,
            pendingBreakMinutes = pendingBreakMinutes,
            takenBreakMinutes = effectiveAppliedBreak,
            requiredBreakMinutes = requiredBreakMinutes,
            remainingNetMinutes = remainingNetMinutes
        )
    }
}
