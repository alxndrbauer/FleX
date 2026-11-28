package com.flex

import android.content.Intent
import com.flex.automation.WorkSessionCoordinator
import com.flex.domain.model.WorkLocation
import com.flex.support.TestDates
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDate

class MainActivityShortcutTest {

    @Test
    fun `shouldHandleShortcutOnCreate returns true only when savedInstanceState is null`() {
        assertThat(shouldHandleShortcutOnCreate(hasSavedInstanceState = false)).isTrue()
        assertThat(shouldHandleShortcutOnCreate(hasSavedInstanceState = true)).isFalse()
    }

    @Test
    fun `cold start NAVIGATE_MONTH sets initialRoute and removes shortcut extra`() {
        val intent = mock<Intent>()
        whenever(intent.getStringExtra(SHORTCUT_ACTION_EXTRA)).thenReturn("NAVIGATE_MONTH")

        var initialRoute: String? = null
        var newIntentRoute: String? = null
        var clockInLocation: WorkLocation? = null

        handleShortcutAction(
            intent = intent,
            isNewIntent = false,
            onboardingCompleted = true,
            onClockIn = { clockInLocation = it },
            onNavigateMonthNewIntent = { newIntentRoute = it },
            onSetInitialRoute = { initialRoute = it }
        )

        assertThat(initialRoute).isEqualTo("month")
        assertThat(newIntentRoute).isNull()
        assertThat(clockInLocation).isNull()
        verify(intent).removeExtra(SHORTCUT_ACTION_EXTRA)
    }

    @Test
    fun `new intent NAVIGATE_MONTH emits navigation only when onboarding is completed`() {
        val completedIntent = mock<Intent>()
        whenever(completedIntent.getStringExtra(SHORTCUT_ACTION_EXTRA)).thenReturn("NAVIGATE_MONTH")
        var navigatedRoute: String? = null

        handleShortcutAction(
            intent = completedIntent,
            isNewIntent = true,
            onboardingCompleted = true,
            onClockIn = {},
            onNavigateMonthNewIntent = { navigatedRoute = it },
            onSetInitialRoute = {}
        )
        assertThat(navigatedRoute).isEqualTo("month")
        verify(completedIntent).removeExtra(SHORTCUT_ACTION_EXTRA)

        val incompleteIntent = mock<Intent>()
        whenever(incompleteIntent.getStringExtra(SHORTCUT_ACTION_EXTRA)).thenReturn("NAVIGATE_MONTH")
        var skippedRoute: String? = null

        handleShortcutAction(
            intent = incompleteIntent,
            isNewIntent = true,
            onboardingCompleted = false,
            onClockIn = {},
            onNavigateMonthNewIntent = { skippedRoute = it },
            onSetInitialRoute = {}
        )
        assertThat(skippedRoute).isNull()
        verify(incompleteIntent).removeExtra(SHORTCUT_ACTION_EXTRA)
    }

    @Test
    fun `CLOCK_IN_OFFICE and CLOCK_IN_HOME_OFFICE dispatch clockIn and remove shortcut extra`() {
        val officeIntent = mock<Intent>()
        whenever(officeIntent.getStringExtra(SHORTCUT_ACTION_EXTRA)).thenReturn("CLOCK_IN_OFFICE")
        val locations = mutableListOf<WorkLocation>()

        handleShortcutAction(
            intent = officeIntent,
            isNewIntent = false,
            onboardingCompleted = true,
            onClockIn = { locations.add(it) },
            onNavigateMonthNewIntent = {},
            onSetInitialRoute = {}
        )
        verify(officeIntent).removeExtra(SHORTCUT_ACTION_EXTRA)

        val homeIntent = mock<Intent>()
        whenever(homeIntent.getStringExtra(SHORTCUT_ACTION_EXTRA)).thenReturn("CLOCK_IN_HOME_OFFICE")
        handleShortcutAction(
            intent = homeIntent,
            isNewIntent = true,
            onboardingCompleted = true,
            onClockIn = { locations.add(it) },
            onNavigateMonthNewIntent = {},
            onSetInitialRoute = {}
        )
        verify(homeIntent).removeExtra(SHORTCUT_ACTION_EXTRA)

        assertThat(locations).containsExactly(WorkLocation.OFFICE, WorkLocation.HOME_OFFICE).inOrder()
    }

    @Test
    fun `performShortcutClockIn triggers holiday callback when clockIn returns false on public holiday`() = runTest {
        val coordinator = mock<WorkSessionCoordinator>()
        val holiday = LocalDate.of(2026, 5, 1)
        whenever(coordinator.clockIn(WorkLocation.OFFICE)).thenReturn(false)

        var holidayBlockedCount = 0
        performShortcutClockIn(
            location = WorkLocation.OFFICE,
            today = holiday,
            workSessionCoordinator = coordinator,
            onHolidayBlocked = { holidayBlockedCount++ }
        )

        verify(coordinator).clockIn(WorkLocation.OFFICE)
        assertThat(holidayBlockedCount).isEqualTo(1)
    }

    @Test
    fun `performShortcutClockIn does not trigger holiday callback on regular workday`() = runTest {
        val coordinator = mock<WorkSessionCoordinator>()
        whenever(coordinator.clockIn(WorkLocation.HOME_OFFICE)).thenReturn(true)

        var holidayBlockedCount = 0
        performShortcutClockIn(
            location = WorkLocation.HOME_OFFICE,
            today = TestDates.FRIDAY,
            workSessionCoordinator = coordinator,
            onHolidayBlocked = { holidayBlockedCount++ }
        )

        verify(coordinator).clockIn(WorkLocation.HOME_OFFICE)
        assertThat(holidayBlockedCount).isEqualTo(0)

        whenever(coordinator.clockIn(WorkLocation.OFFICE)).thenReturn(false)
        performShortcutClockIn(
            location = WorkLocation.OFFICE,
            today = TestDates.FRIDAY,
            workSessionCoordinator = coordinator,
            onHolidayBlocked = { holidayBlockedCount++ }
        )
        assertThat(holidayBlockedCount).isEqualTo(0)
        verify(coordinator, never()).clockOut()
    }
}
