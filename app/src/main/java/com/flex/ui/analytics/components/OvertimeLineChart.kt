package com.flex.ui.analytics.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.flex.domain.model.TimeSeriesPoint
import com.flex.ui.theme.OvertimeDayColor

@Composable
fun OvertimeLineChart(
    data: List<TimeSeriesPoint>,
    modifier: Modifier = Modifier
) {
    TimeSeriesLineChart(
        data = data,
        lineColor = OvertimeDayColor,
        modifier = modifier,
        chartHeight = 300.dp
    )
}
