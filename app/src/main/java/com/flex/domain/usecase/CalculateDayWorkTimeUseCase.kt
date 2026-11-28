package com.flex.domain.usecase

import com.flex.domain.model.BreakPolicy
import com.flex.domain.model.DayType
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkDay
import com.flex.domain.model.WorkLocation
import java.time.Duration
import java.time.LocalTime
import javax.inject.Inject

data class DayWorkTimeResult(
    val grossMinutes: Long,
    val netMinutes: Long,
    val breakMinutes: Long,
    val exceedsMaxHours: Boolean
)

data class LocationMinutesSplit(
    val officeNetMinutes: Long,
    val homeOfficeNetMinutes: Long,
    val officeGrossMinutes: Long,
    val homeOfficeGrossMinutes: Long,
    val totalNetMinutes: Long,
    val totalGrossMinutes: Long
)

class CalculateDayWorkTimeUseCase @Inject constructor() {

    companion object {
        const val MAX_WORK_MINUTES = 600L // 10 hours
        const val BREAK_THRESHOLD_6H = BreakPolicy.THRESHOLD_6H_MINUTES
        const val BREAK_THRESHOLD_9H = BreakPolicy.THRESHOLD_9H_MINUTES
        const val BREAK_30_MIN = BreakPolicy.BREAK_30_MINUTES
        const val BREAK_45_MIN = BreakPolicy.BREAK_45_MINUTES

        /** Sortiert Blöcke und wendet 5-Minuten-Rundung an (erster Start ↓, letztes Ende ↑). */
        fun adjustTimeBlocks(timeBlocks: List<TimeBlock>): List<TimeBlock> {
            val sorted = timeBlocks.sortedBy { it.startTime }
            return sorted.mapIndexed { index, block ->
                if (block.isDuration) return@mapIndexed block
                var start = block.startTime
                var end = block.endTime
                if (index == 0) start = roundDownTo5Min(start)
                if (index == sorted.lastIndex && end != null) end = roundUpTo5Min(end)
                block.copy(startTime = start, endTime = end)
            }
        }

        fun roundDownTo5Min(time: LocalTime): LocalTime {
            val remainder = time.minute % 5
            return if (remainder == 0) time else time.minusMinutes(remainder.toLong())
        }

        fun roundUpTo5Min(time: LocalTime): LocalTime {
            val remainder = time.minute % 5
            return if (remainder == 0) time else time.plusMinutes((5 - remainder).toLong())
        }

        /**
         * Splits a [WorkDay]'s gross and net minutes proportionally between office and home office
         * using a precomputed [dayResult].
         */
        fun splitLocationMinutes(
            day: WorkDay,
            dayResult: DayWorkTimeResult,
            now: LocalTime? = null
        ): LocationMinutesSplit {
            val totalGross = dayResult.grossMinutes
            if (totalGross == 0L) {
                return LocationMinutesSplit(0L, 0L, 0L, 0L, dayResult.netMinutes, 0L)
            }
            val isBusinessTrip = day.dayType == DayType.BUSINESS_TRIP
            val blocks = if (now != null) {
                day.timeBlocks.map { block -> if (block.endTime == null) block.copy(endTime = now) else block }
            } else {
                day.timeBlocks
            }
            val adjustedBlocks = if (isBusinessTrip) {
                blocks.sortedBy { it.startTime }
            } else {
                adjustTimeBlocks(blocks)
            }

            var dayOfficeGross = 0L
            var dayHomeOfficeGross = 0L
            for (block in adjustedBlocks) {
                val blockEnd = block.endTime ?: continue
                val blockMinutes = Duration.between(block.startTime, blockEnd).toMinutes()
                if (blockMinutes <= 0) continue
                if (block.location == WorkLocation.OFFICE || isBusinessTrip) {
                    dayOfficeGross += blockMinutes
                } else {
                    dayHomeOfficeGross += blockMinutes
                }
            }

            val (officeNet, homeOfficeNet) = roundedLocationSplit(
                dayOfficeGross = dayOfficeGross,
                dayHomeOfficeGross = dayHomeOfficeGross,
                netMinutes = dayResult.netMinutes,
                totalGross = totalGross
            )
            return LocationMinutesSplit(
                officeNetMinutes = officeNet,
                homeOfficeNetMinutes = homeOfficeNet,
                officeGrossMinutes = dayOfficeGross,
                homeOfficeGrossMinutes = dayHomeOfficeGross,
                totalNetMinutes = dayResult.netMinutes,
                totalGrossMinutes = totalGross
            )
        }

        private fun roundedLocationSplit(
            dayOfficeGross: Long,
            dayHomeOfficeGross: Long,
            netMinutes: Long,
            totalGross: Long
        ): Pair<Long, Long> = when {
            dayOfficeGross == 0L && dayHomeOfficeGross == 0L -> 0L to 0L
            dayOfficeGross == 0L -> 0L to netMinutes
            dayHomeOfficeGross == 0L -> netMinutes to 0L
            else -> {
                val roundedOffice = ((dayOfficeGross * netMinutes + totalGross / 2) / totalGross)
                    .coerceIn(0L, netMinutes)
                roundedOffice to (netMinutes - roundedOffice)
            }
        }
    }

    operator fun invoke(timeBlocks: List<TimeBlock>): DayWorkTimeResult {
        return invoke(timeBlocks, isBusinessTrip = false)
    }

    operator fun invoke(
        timeBlocks: List<TimeBlock>,
        isBusinessTrip: Boolean
    ): DayWorkTimeResult {
        if (timeBlocks.isEmpty()) {
            return DayWorkTimeResult(0, 0, 0, false)
        }

        // Business trips: no 5-min rounding (minutengenau, Wohnungstür zu Wohnungstür)
        val adjusted = if (isBusinessTrip) {
            timeBlocks.sortedBy { it.startTime }
        } else {
            adjustTimeBlocks(timeBlocks)
        }

        // Calculate gross time per block
        var totalGrossMinutes = 0L
        for (block in adjusted) {
            val end = block.endTime ?: continue // skip blocks without end
            val duration = Duration.between(block.startTime, end).toMinutes()
            if (duration > 0) totalGrossMinutes += duration
        }

        // If all blocks are duration-based (Gesamtzeit / Planung), skip break deduction
        val completedBlocks = adjusted.filter { it.endTime != null }
        val allDurationBased = completedBlocks.isNotEmpty() && completedBlocks.all { it.isDuration }

        if (allDurationBased) {
            val exceedsMax = if (isBusinessTrip) false else totalGrossMinutes > MAX_WORK_MINUTES
            return DayWorkTimeResult(
                grossMinutes = totalGrossMinutes,
                netMinutes = if (isBusinessTrip) totalGrossMinutes else minOf(totalGrossMinutes, MAX_WORK_MINUTES),
                breakMinutes = 0,
                exceedsMaxHours = exceedsMax
            )
        }

        // Calculate gaps between consecutive blocks.
        // Also counts the gap between the last completed block and a running block,
        // so that a break already taken is not deducted again.
        val totalGapMinutes = BreakPolicy.calculateGapMinutes(adjusted)

        // Determine required legal break (graduated: up to 30 min for >6h, up to 15 min extra for >9h net)
        val stage1Break = if (totalGrossMinutes > BREAK_THRESHOLD_6H)
            minOf(totalGrossMinutes - BREAK_THRESHOLD_6H, BREAK_30_MIN)
        else 0L
        val afterStage1 = totalGrossMinutes - stage1Break
        val stage2Break = if (afterStage1 > BREAK_THRESHOLD_9H)
            minOf(afterStage1 - BREAK_THRESHOLD_9H, BREAK_45_MIN - BREAK_30_MIN)
        else 0L
        val requiredBreak = stage1Break + stage2Break

        val effectiveBreak: Long
        val netMinutes: Long

        if (adjusted.size <= 1) {
            // Single block (completed or running): apply automatic break
            effectiveBreak = requiredBreak
            netMinutes = totalGrossMinutes - effectiveBreak
        } else {
            // Multiple blocks: gaps count as breaks, top up if insufficient.
            // Includes gap to a running block so an existing break is not double-counted.
            effectiveBreak = maxOf(totalGapMinutes, requiredBreak)
            netMinutes = totalGrossMinutes - (effectiveBreak - totalGapMinutes).coerceAtLeast(0)
        }

        val cappedNet = netMinutes.coerceAtLeast(0)
        val exceedsMax = if (isBusinessTrip) false else cappedNet > MAX_WORK_MINUTES

        return DayWorkTimeResult(
            grossMinutes = totalGrossMinutes,
            netMinutes = if (isBusinessTrip) cappedNet else minOf(cappedNet, MAX_WORK_MINUTES),
            breakMinutes = effectiveBreak,
            exceedsMaxHours = exceedsMax
        )
    }

    /**
     * Splits a [WorkDay]'s gross and net minutes proportionally between office and home office.
     * Business trips count all blocks toward office; when [now] is provided, running blocks are
     * resolved to [now].
     */
    fun splitLocationMinutes(day: WorkDay, now: LocalTime? = null): LocationMinutesSplit {
        val isBusinessTrip = day.dayType == DayType.BUSINESS_TRIP
        val blocks = if (now != null) {
            day.timeBlocks.map { block -> if (block.endTime == null) block.copy(endTime = now) else block }
        } else {
            day.timeBlocks
        }
        val result = invoke(blocks, isBusinessTrip = isBusinessTrip)
        return splitLocationMinutes(day, result, now)
    }

}
