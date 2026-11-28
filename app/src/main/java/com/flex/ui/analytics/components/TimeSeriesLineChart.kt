package com.flex.ui.analytics.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flex.domain.model.TimeSeriesPoint
import com.flex.ui.format.TimeFormatters
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineModel
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * Shared empty-state placeholder for analytics charts.
 */
@Composable
fun ChartEmptyState(
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Center
) {
    Text(
        text = "Keine Daten für diesen Zeitraum",
        modifier = modifier.fillMaxWidth(),
        textAlign = textAlign,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Shared line chart for time-series values stored in minutes (displayed in hours).
 */
@Composable
fun TimeSeriesLineChart(
    data: List<TimeSeriesPoint>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 220.dp
) {
    if (data.isEmpty()) {
        ChartEmptyState(modifier = modifier)
        return
    }

    val (isDaily, xLabels) = remember(data) { computeTimeSeriesXAxisLabels(data) }

    val bottomFormatter = remember(xLabels) {
        CartesianValueFormatter { _, x, _ ->
            xLabels.getOrElse(x.toInt()) { x.toInt().toString() }
        }
    }
    val startFormatter = remember {
        CartesianValueFormatter { _, y, _ ->
            "${String.format(Locale.GERMAN, "%.1f", y)}h"
        }
    }

    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(data) {
        modelProducer.runTransaction {
            lineModel {
                series(data.map { it.value / 60.0 })
            }
        }
    }

    val marker = rememberChartMarker(valueSuffix = "h")
    val lineLayer = rememberLineCartesianLayer(
        lineProvider = LineCartesianLayer.LineProvider.series(
            LineCartesianLayer.rememberLine(
                fill = LineCartesianLayer.LineFill.single(Fill(lineColor)),
                stroke = LineCartesianLayer.LineStroke.Continuous(thickness = 2.5.dp, cap = StrokeCap.Round),
                areaFill = LineCartesianLayer.AreaFill.single(
                    Fill(
                        Brush.verticalGradient(
                            listOf(lineColor.copy(alpha = 0.32f), Color.Transparent)
                        )
                    )
                )
            )
        )
    )

    key(isDaily) {
        CartesianChartHost(
            chart = rememberCartesianChart(
                lineLayer,
                startAxis = VerticalAxis.rememberStart(valueFormatter = startFormatter),
                bottomAxis = HorizontalAxis.rememberBottom(valueFormatter = bottomFormatter),
                marker = marker
            ),
            modelProducer = modelProducer,
            modifier = modifier
                .fillMaxWidth()
                .height(chartHeight)
        )
    }
}

internal data class TimeSeriesXAxis(
    val isDaily: Boolean,
    val labels: List<String>
)

internal fun computeTimeSeriesXAxisLabels(data: List<TimeSeriesPoint>): TimeSeriesXAxis {
    if (data.isEmpty()) return TimeSeriesXAxis(isDaily = false, labels = emptyList())
    val byMonth = data.groupBy { YearMonth.from(it.date) }
    val isDaily = byMonth.any { it.value.size > 1 } || data.any { it.date.dayOfMonth != 1 }
    val isMultiMonthDaily = isDaily && byMonth.size > 1
    val labels = when {
        isMultiMonthDaily -> data.map { it.date.format(TimeFormatters.DATE_DD_MM) }
        isDaily -> data.map { it.date.dayOfMonth.toString() }
        else -> data.map { it.date.month.getDisplayName(TextStyle.SHORT, Locale.GERMAN) }
    }
    return TimeSeriesXAxis(isDaily = isDaily, labels = labels)
}
