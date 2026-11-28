package com.flex.ui.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test
import java.time.YearMonth

class FlexNavGraphHelperTest {

    @Test
    fun `resolveStartDestination always returns a registered Screen route`() {
        val registeredRoutes = setOf(
            Screen.Home.route,
            Screen.Onboarding.route,
            Screen.Month.route,
            Screen.Planning.route,
            Screen.Dashboard.route,
            Screen.Analytics.route,
            Screen.Year.route,
            Screen.Settings.route
        )

        val completedStart = resolveStartDestination(onboardingCompleted = true)
        val onboardingStart = resolveStartDestination(onboardingCompleted = false)

        assertThat(completedStart).isEqualTo(Screen.Home.route)
        assertThat(completedStart).isIn(registeredRoutes)
        assertThat(onboardingStart).isEqualTo(Screen.Onboarding.route)
        assertThat(onboardingStart).isIn(registeredRoutes)
        assertThat(completedStart).isNotEqualTo(Screen.Month.createRoute())
    }

    @Test
    fun `shouldNavigateInitialRoute navigates only when initialRoute is non-null and not onboarding`() {
        assertThat(shouldNavigateInitialRoute("month", Screen.Home.route)).isTrue()
        assertThat(shouldNavigateInitialRoute("month", Screen.Onboarding.route)).isFalse()
        assertThat(shouldNavigateInitialRoute(null, Screen.Home.route)).isFalse()
        assertThat(shouldNavigateInitialRoute(null, Screen.Onboarding.route)).isFalse()
    }

    @Test
    fun `topLevelNavOptions configures popUpTo startDestination with saveState and launchSingleTop`() {
        val startId = 42
        val yearToMonthOptions = topLevelNavOptions(
            startDestinationId = startId,
            restoreSavedState = false
        )
        assertThat(yearToMonthOptions.popUpToId).isEqualTo(startId)
        assertThat(yearToMonthOptions.shouldPopUpToSaveState()).isTrue()
        assertThat(yearToMonthOptions.shouldLaunchSingleTop()).isTrue()
        assertThat(yearToMonthOptions.shouldRestoreState()).isFalse()

        val defaultTabOptions = topLevelNavOptions(startDestinationId = startId)
        assertThat(defaultTabOptions.popUpToId).isEqualTo(startId)
        assertThat(defaultTabOptions.shouldPopUpToSaveState()).isTrue()
        assertThat(defaultTabOptions.shouldLaunchSingleTop()).isTrue()
        assertThat(defaultTabOptions.shouldRestoreState()).isTrue()
    }

    @Test
    fun `YearMonth routes match registered Month and Planning route patterns`() {
        val ym = YearMonth.of(2026, 10)
        assertThat(Screen.Month.createRoute(ym)).isEqualTo("month?yearMonth=2026-10")
        assertThat(Screen.Planning.createRoute(ym)).isEqualTo("planning?yearMonth=2026-10")
    }
}
