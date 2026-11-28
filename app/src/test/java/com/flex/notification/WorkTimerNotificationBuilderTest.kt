package com.flex.notification

import android.content.Context
import com.flex.domain.model.WorkLocation
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import java.time.LocalTime
import java.time.ZoneId

class WorkTimerNotificationBuilderTest {

    @Nested
    @DisplayName("createProgressStyleSpec (#2)")
    inner class ProgressStyleSpecTests {

        @Test
        fun zeroTarget_zeroNet_producesPositiveSegmentAndNoInvalidPoints() {
            val spec = createProgressStyleSpec(
                netMinutes = 0L,
                targetMinutes = 0L,
                isOvertime = false
            )

            assertThat(spec.progress).isEqualTo(0)
            assertThat(spec.segmentLengths).containsExactly(1)
            assertThat(spec.pointPositions).isEmpty()
        }

        @Test
        fun zeroTarget_positiveNetOvertime_usesNetAsSinglePositiveSegment() {
            val spec = createProgressStyleSpec(
                netMinutes = 120L,
                targetMinutes = 0L,
                isOvertime = true
            )

            assertThat(spec.progress).isEqualTo(120)
            assertThat(spec.segmentLengths).containsExactly(120)
            assertThat(spec.pointPositions).isEmpty()
        }

        @Test
        fun negativeTargetAndNet_clampsProgressToZeroAndUsesPositiveSegment() {
            val spec = createProgressStyleSpec(
                netMinutes = -10L,
                targetMinutes = -30L,
                isOvertime = false
            )

            assertThat(spec.progress).isEqualTo(0)
            assertThat(spec.segmentLengths).containsExactly(1)
            assertThat(spec.pointPositions).isEmpty()
        }

        @Test
        fun exactTargetWithOvertimeFlagTrue_doesNotEmitZeroLengthOvertimeSegment() {
            val spec = createProgressStyleSpec(
                netMinutes = 480L,
                targetMinutes = 480L,
                isOvertime = true
            )

            assertThat(spec.progress).isEqualTo(480)
            assertThat(spec.segmentLengths).containsExactly(360, 120).inOrder()
            assertThat(spec.pointPositions).containsExactly(360)
        }

        @Test
        fun targetEquals540_withOvertime_deduplicatesPointAt540() {
            val spec = createProgressStyleSpec(
                netMinutes = 600L,
                targetMinutes = 540L,
                isOvertime = true
            )

            assertThat(spec.progress).isEqualTo(600)
            assertThat(spec.segmentLengths).containsExactly(360, 180, 60).inOrder()
            assertThat(spec.pointPositions).containsExactly(360, 540).inOrder()
        }

        @Test
        fun targetBelowSixHours_emitsSingleSegmentAndNoEndCapPoint() {
            val spec = createProgressStyleSpec(
                netMinutes = 150L,
                targetMinutes = 300L,
                isOvertime = false
            )

            assertThat(spec.progress).isEqualTo(150)
            assertThat(spec.segmentLengths).containsExactly(300)
            assertThat(spec.pointPositions).isEmpty()
        }

        @Test
        fun standardEightHourDayWithOvertime_emitsThreeSegmentsAndThreeValidPoints() {
            val spec = createProgressStyleSpec(
                netMinutes = 560L,
                targetMinutes = 480L,
                isOvertime = true
            )

            val total = spec.segmentLengths.sum()
            assertThat(spec.progress).isEqualTo(560)
            assertThat(spec.segmentLengths).containsExactly(360, 120, 80).inOrder()
            assertThat(spec.pointPositions).containsExactly(360, 480, 540).inOrder()
            assertThat(spec.pointPositions.all { it in 1 until total }).isTrue()
        }
    }

    @Nested
    @DisplayName("Timezone & BusinessTrip (#17)")
    inner class TimezoneAndLocationTests {

        @Test
        fun computeStartEpochMillis_usesInjectedClockZoneAcrossDifferentTimezones() {
            val context = mockk<Context>(relaxed = true)
            val nyZone = ZoneId.of("America/New_York")
            val tokyoZone = ZoneId.of("Asia/Tokyo")
            val nyBuilder = WorkTimerNotificationBuilder(
                context = context,
                clock = fixedClock(date = TestDates.FRIDAY, time = LocalTime.of(12, 0), zone = nyZone)
            )
            val tokyoBuilder = WorkTimerNotificationBuilder(
                context = context,
                clock = fixedClock(date = TestDates.FRIDAY, time = LocalTime.of(12, 0), zone = tokyoZone)
            )

            val blockStart = LocalTime.of(8, 0)
            val breakMinutes = 30L
            val expectedNy = TestDates.FRIDAY.atTime(blockStart).atZone(nyZone)
                .toInstant().toEpochMilli() + breakMinutes * 60_000L
            val expectedTokyo = TestDates.FRIDAY.atTime(blockStart).atZone(tokyoZone)
                .toInstant().toEpochMilli() + breakMinutes * 60_000L

            assertThat(nyBuilder.computeStartEpochMillis(blockStart, breakMinutes)).isEqualTo(expectedNy)
            assertThat(tokyoBuilder.computeStartEpochMillis(blockStart, breakMinutes)).isEqualTo(expectedTokyo)
        }

        @Test
        fun resolveNotificationLocationLabel_returnsDienstreiseOnBusinessTrip() {
            assertThat(resolveNotificationLocationLabel(WorkLocation.OFFICE, isBusinessTrip = true))
                .isEqualTo("Dienstreise")
            assertThat(resolveNotificationLocationLabel(WorkLocation.HOME_OFFICE, isBusinessTrip = true))
                .isEqualTo("Dienstreise")
            assertThat(resolveNotificationLocationLabel(WorkLocation.OFFICE, isBusinessTrip = false))
                .isEqualTo("Büro")
            assertThat(resolveNotificationLocationLabel(WorkLocation.HOME_OFFICE, isBusinessTrip = false))
                .isEqualTo("Home-Office")
        }
    }
}
