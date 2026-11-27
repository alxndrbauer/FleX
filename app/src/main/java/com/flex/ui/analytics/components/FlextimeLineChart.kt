package com.flex.ui.analytics.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.flex.domain.model.TimeSeriesPoint

@Composable
fun FlextimeLineChart(
    data: List<TimeSeriesPoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 220.dp
) {
    TimeSeriesLineChart(
        data = data,
        lineColor = MaterialTheme.colorScheme.primary,
        modifier = modifier,
        chartHeight = chartHeight
    )
}
