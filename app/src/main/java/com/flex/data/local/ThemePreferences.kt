package com.flex.data.local

import android.content.Context
import android.content.SharedPreferences
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ThemePreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        runCatching {
            ThemeMode.valueOf(prefs.getString(KEY_THEME_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
        }.getOrDefault(ThemeMode.SYSTEM)
    )
    val themeModeFlow: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    private val _gaugeColorScheme = MutableStateFlow(
        runCatching {
            GaugeColorScheme.valueOf(
                prefs.getString(KEY_GAUGE_COLOR_SCHEME, GaugeColorScheme.THEME.name) ?: GaugeColorScheme.THEME.name
            )
        }.getOrDefault(GaugeColorScheme.THEME)
    )
    val gaugeColorSchemeFlow: StateFlow<GaugeColorScheme> = _gaugeColorScheme.asStateFlow()

    fun setGaugeColorScheme(scheme: GaugeColorScheme) {
        prefs.edit().putString(KEY_GAUGE_COLOR_SCHEME, scheme.name).apply()
        _gaugeColorScheme.value = scheme
    }

    companion object {
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_GAUGE_COLOR_SCHEME = "gauge_color_scheme"
    }
}
