package com.flex.notification

import com.flex.domain.model.WorkLocation

internal const val BREAK_THRESHOLD_MINUTES = 360
private const val SECOND_BREAK_THRESHOLD_MINUTES = 540
private const val MIN_SEGMENT_LENGTH = 1L

internal data class ProgressStyleSpec(
    val progress: Int,
    val segmentLengths: List<Int>,
    val pointPositions: List<Int>
)

internal fun createProgressStyleSpec(
    netMinutes: Long,
    targetMinutes: Long,
    isOvertime: Boolean
): ProgressStyleSpec {
    val safeProgress = netMinutes.coerceAtLeast(0L).toInt()
    if (targetMinutes <= 0L) {
        return ProgressStyleSpec(
            progress = safeProgress,
            segmentLengths = listOf(netMinutes.coerceAtLeast(MIN_SEGMENT_LENGTH).toInt()),
            pointPositions = emptyList()
        )
    }

    val targetInt = targetMinutes.toInt()
    val seg1 = BREAK_THRESHOLD_MINUTES.coerceAtMost(targetInt)
    val seg2 = (targetInt - BREAK_THRESHOLD_MINUTES).takeIf { it > 0 }
    val seg3 = (netMinutes - targetMinutes).toInt().takeIf { isOvertime && it > 0 }

    val segments = listOfNotNull(seg1, seg2, seg3)
    val totalLength = segments.sum()

    val points = buildList {
        if (targetMinutes > BREAK_THRESHOLD_MINUTES) {
            add(BREAK_THRESHOLD_MINUTES)
        }
        add(targetInt)
        if (netMinutes > SECOND_BREAK_THRESHOLD_MINUTES) {
            add(SECOND_BREAK_THRESHOLD_MINUTES)
        }
    }.distinct().filter { it in 1 until totalLength }.sorted()

    return ProgressStyleSpec(
        progress = safeProgress,
        segmentLengths = segments,
        pointPositions = points
    )
}

internal fun resolveNotificationLocationLabel(
    location: WorkLocation,
    isBusinessTrip: Boolean
): String = if (isBusinessTrip) {
    "Dienstreise"
} else {
    when (location) {
        WorkLocation.OFFICE -> "Büro"
        WorkLocation.HOME_OFFICE -> "Home-Office"
    }
}
