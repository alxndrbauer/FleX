package com.flex.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.unit.ColorProvider
import com.flex.R
import com.flex.domain.model.WorkLocation
import dagger.hilt.android.EntryPointAccessors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

internal data class WidgetStatusPillData(
    val label: String,
    val iconRes: Int,
    val bg: ColorProvider,
    val color: ColorProvider
)

internal suspend fun GlanceAppWidget.provideFlexGlance(
    context: Context,
    content: @Composable (state: WidgetState, entryPoint: FlexWidgetEntryPoint) -> Unit
): Nothing {
    val entryPoint = EntryPointAccessors.fromApplication(
        context.applicationContext,
        FlexWidgetEntryPoint::class.java
    )
    val dataProvider = entryPoint.flexWidgetDataProvider()
    val initialState = dataProvider.getWidgetState()

    provideContent {
        GlanceTheme {
            val state by dataProvider.getWidgetStateFlow().collectAsState(initial = initialState)
            content(state, entryPoint)
        }
    }
}

@Composable
internal fun resolveWidgetStatusPill(state: WidgetState): WidgetStatusPillData = when {
    state.isClockRunning -> {
        val isOffice = state.currentLocation == WorkLocation.OFFICE
        WidgetStatusPillData(
            label = if (isOffice) "Büro" else "Home-Office",
            iconRes = if (isOffice) R.drawable.ic_widget_office else R.drawable.ic_widget_home,
            bg = if (isOffice) GlanceTheme.colors.primaryContainer else GlanceTheme.colors.secondaryContainer,
            color = if (isOffice) GlanceTheme.colors.onPrimaryContainer else GlanceTheme.colors.onSecondaryContainer
        )
    }
    state.isPaused -> WidgetStatusPillData(
        label = "Pause",
        iconRes = R.drawable.ic_widget_pause,
        bg = GlanceTheme.colors.tertiaryContainer,
        color = GlanceTheme.colors.onTertiaryContainer
    )
    state.isHoliday -> WidgetStatusPillData(
        label = "Feiertag",
        iconRes = R.drawable.ic_widget_dot,
        bg = GlanceTheme.colors.surfaceVariant,
        color = GlanceTheme.colors.onSurfaceVariant
    )
    else -> WidgetStatusPillData(
        label = "Ausgestempelt",
        iconRes = R.drawable.ic_widget_dot,
        bg = GlanceTheme.colors.surfaceVariant,
        color = GlanceTheme.colors.onSurfaceVariant
    )
}

internal fun widgetDayNightColor(day: Color, night: Color): ColorProvider =
    DayNightColorProvider(day = day, night = night)

internal object WidgetTimeFormatters {
    private val headerDateFormatter = DateTimeFormatter.ofPattern("EEE, d. MMM", Locale.GERMAN)

    fun formatMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60
        val m = safe % 60
        return "%02d:%02d".format(h, m)
    }

    fun formatFlextime(minutes: Long): String {
        val sign = if (minutes >= 0) "+" else "-"
        val absMinutes = abs(minutes)
        val h = absMinutes / 60
        val m = absMinutes % 60
        return "%s%02d:%02d Std.".format(sign, h, m)
    }

    fun formatHeaderDate(date: LocalDate): String = headerDateFormatter.format(date)

    fun formatDigitalTime(minutes: Long): Pair<String, String> {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60
        val m = safe % 60
        return "%02d".format(h) to "%02d".format(m)
    }

    fun formatWorkedHours(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60
        val m = safe % 60
        return "%02d:%02d Std.".format(h, m)
    }

    fun formatHoursMinutes(minutes: Long): String {
        val safe = minutes.coerceAtLeast(0L)
        val h = safe / 60
        val m = safe % 60
        return if (h > 0) "${h}h ${m}m" else "${m}min"
    }

    fun formatSignedHoursMinutes(minutes: Long): String {
        val sign = if (minutes >= 0) "+" else "-"
        val absMinutes = abs(minutes)
        val h = absMinutes / 60
        val m = absMinutes % 60
        return "$sign${h}h ${m}m"
    }
}
