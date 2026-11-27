package com.flex.data.local

import android.content.Context
import android.content.SharedPreferences
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.ThemeMode
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import org.junit.jupiter.api.Test

class ThemePreferencesTest {

    @Test
    fun `corrupted theme mode falls back to SYSTEM instead of throwing`() {
        val prefs = mockk<SharedPreferences>()
        every { prefs.getString("theme_mode", ThemeMode.SYSTEM.name) } returns "INVALID_MODE"
        every { prefs.getString("gauge_color_scheme", GaugeColorScheme.THEME.name) } returns "INVALID_SCHEME"

        val context = mockk<Context> {
            every { getSharedPreferences("theme_prefs", Context.MODE_PRIVATE) } returns prefs
        }

        val themePrefs = ThemePreferences(context)

        assertThat(themePrefs.themeModeFlow.value).isEqualTo(ThemeMode.SYSTEM)
        assertThat(themePrefs.gaugeColorSchemeFlow.value).isEqualTo(GaugeColorScheme.THEME)
    }
}
