package com.flex.notification

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.slot
import io.mockk.unmockkAll
import io.mockk.verify
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class BreakWarningSchedulerTest {

    private lateinit var context: Context
    private lateinit var workManager: WorkManager

    @BeforeEach
    fun setUp() {
        context = mockk(relaxed = true)
        workManager = mockk(relaxed = true)
        mockkObject(WorkManager.Companion)
        every { WorkManager.getInstance(any()) } returns workManager
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `scheduleWarning uses REPLACE policy and schedules 6h delay from clockInTime`() {
        val clock = fixedClock(date = TestDates.MONDAY, time = LocalTime.of(8, 0))
        val scheduler = BreakWarningScheduler(context, clock)
        val policySlot = slot<ExistingWorkPolicy>()
        val requestSlot = slot<OneTimeWorkRequest>()

        scheduler.scheduleWarning(LocalTime.of(8, 0))

        verify {
            workManager.enqueueUniqueWork(
                "break_warning",
                capture(policySlot),
                capture(requestSlot)
            )
        }
        assertThat(policySlot.captured).isEqualTo(ExistingWorkPolicy.REPLACE)
        assertThat(requestSlot.captured.workSpec.initialDelay)
            .isEqualTo(TimeUnit.MINUTES.toMillis(360))
    }

    @Test
    fun `scheduleWarning after 18_00 does not wrap midnight and schedules remaining minutes`() {
        val clock = fixedClock(date = TestDates.MONDAY, time = LocalTime.of(20, 5))
        val scheduler = BreakWarningScheduler(context, clock)
        val requestSlot = slot<OneTimeWorkRequest>()

        scheduler.scheduleWarning(LocalTime.of(20, 0))

        verify {
            workManager.enqueueUniqueWork(
                "break_warning",
                ExistingWorkPolicy.REPLACE,
                capture(requestSlot)
            )
        }
        assertThat(requestSlot.captured.workSpec.initialDelay)
            .isEqualTo(TimeUnit.MINUTES.toMillis(355))
    }

    @Test
    fun `scheduleWarning when 6h already passed schedules with zero delay`() {
        val clock = fixedClock(date = TestDates.MONDAY, time = LocalTime.of(14, 30))
        val scheduler = BreakWarningScheduler(context, clock)
        val requestSlot = slot<OneTimeWorkRequest>()

        scheduler.scheduleWarning(LocalTime.of(8, 0))

        verify {
            workManager.enqueueUniqueWork(
                "break_warning",
                ExistingWorkPolicy.REPLACE,
                capture(requestSlot)
            )
        }
        assertThat(requestSlot.captured.workSpec.initialDelay).isEqualTo(0L)
    }

    @Test
    fun `cancelWarning cancels unique work`() {
        val clock = fixedClock(date = TestDates.MONDAY, time = LocalTime.of(10, 0))
        val scheduler = BreakWarningScheduler(context, clock)

        scheduler.cancelWarning()

        verify { workManager.cancelUniqueWork("break_warning") }
    }
}
