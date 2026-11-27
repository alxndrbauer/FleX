package com.flex.domain.model

import java.time.Duration

/**
 * Statutory ArbZG break thresholds and shared gap-calculation helpers.
 */
object BreakPolicy {
    const val THRESHOLD_6H_MINUTES = 360L
    const val THRESHOLD_9H_MINUTES = 540L
    const val BREAK_30_MINUTES = 30L
    const val BREAK_45_MINUTES = 45L
    const val MIN_QUALIFYING_BREAK_MINUTES = 15L

    /**
     * Sums positive gaps between consecutive [TimeBlock]s in [sortedBlocks].
     *
     * @param minGapMinutes Minimum gap duration (in minutes) required to count.
     * @param untilIndex Exclusive upper index for the first block of each pair; defaults to `sortedBlocks.lastIndex`.
     */
    fun calculateGapMinutes(
        sortedBlocks: List<TimeBlock>,
        minGapMinutes: Long = 0L,
        untilIndex: Int = sortedBlocks.lastIndex
    ): Long {
        if (sortedBlocks.size < 2 || untilIndex <= 0) return 0L
        var totalGapMinutes = 0L
        val limit = minOf(untilIndex, sortedBlocks.lastIndex)
        for (i in 0 until limit) {
            val currentEnd = sortedBlocks[i].endTime ?: continue
            val nextStart = sortedBlocks[i + 1].startTime
            val gap = Duration.between(currentEnd, nextStart).toMinutes()
            if (gap > 0 && gap >= minGapMinutes) {
                totalGapMinutes += gap
            }
        }
        return totalGapMinutes
    }
}
