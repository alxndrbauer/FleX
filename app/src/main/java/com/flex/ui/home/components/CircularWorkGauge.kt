package com.flex.ui.home.components

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.R
import com.flex.domain.model.GaugeColorScheme
import com.flex.ui.format.TimeFormatters
import com.flex.ui.theme.ClassicGreenGauge
import com.flex.ui.theme.LocalGaugeColorScheme

/**
 * Modern circular progress gauge inspired by Google Health / Fitbit styling.
 * Features a thick 360° progress ring with inner tinted surface, smooth animated sweep,
 * hours embedded directly into the ring stroke, overtime arc with cutout and crisp border,
 * Google Health style overtime badge at 6 o'clock, and center hero percentage with sunset pill.
 */
@Composable
fun CircularWorkGauge(
    netTimeText: String,
    targetText: String,
    progress: Float,
    isClockRunning: Boolean,
    dailyGoalReached: Boolean,
    statusLabel: String?,
    statusColor: Color,
    modifier: Modifier = Modifier,
    projectedEndTime: String? = null,
    overtimeMinutes: Int = 0,
    sizeDp: Int = 152
) {
    val animatedTotalProgress by animateFloatAsState(
        targetValue = progress.coerceAtLeast(0f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "gauge_progress"
    )
    val baseProgress = animatedTotalProgress.coerceIn(0f, 1f)
    val overtimeProgress = (animatedTotalProgress - 1f).coerceIn(0f, 1f)

    // Subtle breathing pulse when recording
    val pulseAlpha = if (isClockRunning) {
        val infiniteTransition = rememberInfiniteTransition(label = "pulse_transition")
        val animatedAlpha by infiniteTransition.animateFloat(
            initialValue = 0.25f,
            targetValue = 0.75f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse_alpha"
        )
        animatedAlpha
    } else {
        0f
    }

    // Colour source: app theme (default) or the fixed classic green
    val colors = MaterialTheme.colorScheme
    val classic = LocalGaugeColorScheme.current == GaugeColorScheme.CLASSIC_GREEN
    val ringColor = if (classic) ClassicGreenGauge.ring else colors.primary
    val overtimeBandColor = if (classic) ClassicGreenGauge.overtimeBand else colors.tertiaryContainer
    val overtimeOutlineColor = if (classic) ClassicGreenGauge.outline else colors.surface
    val centerColor = if (classic) ClassicGreenGauge.center else colors.primaryContainer
    val trackColor = if (classic) ClassicGreenGauge.track else colors.surfaceContainerHighest
    val textColor = if (classic) ClassicGreenGauge.text else colors.onPrimaryContainer
    val overtimeTextColor = if (classic) ClassicGreenGauge.text else colors.onTertiaryContainer
    val chipContentColor = if (classic) ClassicGreenGauge.ring else colors.onPrimaryContainer

    val otTextPaint = remember {
        Paint().apply {
            isAntiAlias = true
            color = android.graphics.Color.WHITE
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.LEFT
        }
    }
    val taperPath = remember { androidx.compose.ui.graphics.Path() }
    val tipCapPath = remember { androidx.compose.ui.graphics.Path() }
    val textArcPath = remember { Path() }

    Box(
        modifier = modifier.size(sizeDp.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp.dp)) {
            val strokeWidth = CircularWorkGaugeGeometry.STROKE_DP.dp.toPx()
            // Ring fills the layout box, so its outer edge touches the box edges
            val diameter = size.minDimension - strokeWidth
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            // Inner circle: dark green centre
            drawCircle(
                color = centerColor,
                radius = (diameter - strokeWidth) / 2f - 1.dp.toPx(),
                center = center
            )

            // Full 360° Background Track
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth)
            )

            // Pulsing glow when running and not yet reached goal
            if (isClockRunning && baseProgress > 0f && !dailyGoalReached) {
                drawArc(
                    color = ringColor.copy(alpha = pulseAlpha * 0.35f),
                    startAngle = CircularWorkGaugeGeometry.START_ANGLE,
                    sweepAngle = (baseProgress * 360f).coerceAtLeast(4f),
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth + 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            // Base progress arc: solid ring colour, starts at 12 o'clock = -90°
            if (baseProgress > CircularWorkGaugeGeometry.OVERTIME_VISIBILITY_THRESHOLD) {
                drawArc(
                    color = ringColor,
                    startAngle = CircularWorkGaugeGeometry.START_ANGLE,
                    sweepAngle = baseProgress * 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Overtime band: solid dark green, centred on the ring, starts at 12 o'clock and runs clockwise
            if (CircularWorkGaugeGeometry.isOvertimeVisible(overtimeProgress, overtimeMinutes)) {
                val outlineWidth = CircularWorkGaugeGeometry.OUTLINE_DP.dp.toPx()
                val geometry = CircularWorkGaugeGeometry.computeOvertimeGeometry(
                    centerX = center.x,
                    centerY = center.y,
                    diameter = diameter,
                    strokeWidth = strokeWidth,
                    outlineWidth = outlineWidth,
                    overtimeProgress = overtimeProgress
                )
                val bandTopLeft = Offset(
                    center.x - geometry.bandCenterRadius,
                    center.y - geometry.bandCenterRadius
                )
                val bandSize = Size(geometry.bandCenterRadius * 2f, geometry.bandCenterRadius * 2f)

                // Subtle live pulse on the band while running
                if (isClockRunning) {
                    drawArc(
                        color = overtimeBandColor.copy(alpha = pulseAlpha * 0.35f),
                        startAngle = geometry.drawStart,
                        sweepAngle = geometry.drawSweep,
                        useCenter = false,
                        topLeft = bandTopLeft,
                        size = bandSize,
                        style = Stroke(width = geometry.bandWidth + 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // 1. Tapered outer outline: width grows linearly from 0.1 px at 12 o'clock to full outline width at tip
                taperPath.reset()
                geometry.taperOutlinePoints.forEachIndexed { index, point ->
                    if (index == 0) taperPath.moveTo(point.x, point.y) else taperPath.lineTo(point.x, point.y)
                }
                taperPath.close()
                drawPath(path = taperPath, color = overtimeOutlineColor)

                // 2. Rounded tip cap at the clockwise end, full outline width
                tipCapPath.reset()
                tipCapPath.arcTo(
                    Rect(
                        geometry.tipCapLeft,
                        geometry.tipCapTop,
                        geometry.tipCapRight,
                        geometry.tipCapBottom
                    ),
                    geometry.tipAngle,
                    180f,
                    forceMoveTo = true
                )
                drawPath(
                    path = tipCapPath,
                    color = overtimeOutlineColor,
                    style = Stroke(width = outlineWidth, cap = StrokeCap.Butt)
                )

                // 3. Full inner circle outline
                drawCircle(
                    color = overtimeOutlineColor,
                    radius = geometry.innerOutlineRadius,
                    center = center,
                    style = Stroke(width = outlineWidth)
                )

                // 4. Overtime band arc
                drawArc(
                    color = overtimeBandColor,
                    startAngle = geometry.drawStart,
                    sweepAngle = geometry.drawSweep,
                    useCenter = false,
                    topLeft = bandTopLeft,
                    size = bandSize,
                    style = Stroke(width = geometry.bandWidth, cap = StrokeCap.Round)
                )

                // 5. Overtime text on the band's centreline
                if (overtimeMinutes > 0) {
                    val otText = TimeFormatters.formatSignedMinutes(overtimeMinutes.toLong())
                    otTextPaint.textSize = CircularWorkGaugeGeometry.OVERTIME_TEXT_DP.sp.toPx()
                    otTextPaint.color = overtimeTextColor.toArgb()

                    val fm = otTextPaint.fontMetrics
                    val labelMetrics = CircularWorkGaugeGeometry.computeOvertimeLabelMetrics(
                        diameter = diameter,
                        sweep = geometry.sweep,
                        textWidth = otTextPaint.measureText(otText),
                        ascent = fm.ascent,
                        descent = fm.descent
                    )

                    textArcPath.reset()
                    textArcPath.addArc(
                        topLeft.x,
                        topLeft.y,
                        topLeft.x + diameter,
                        topLeft.y + diameter,
                        labelMetrics.textArcStartAngle,
                        labelMetrics.textArcSweepAngle
                    )

                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawTextOnPath(
                            otText,
                            textArcPath,
                            labelMetrics.hOffset,
                            labelMetrics.vOffset,
                            otTextPaint
                        )
                    }
                }
            }
        }

        // Inner stats column: Main worked time + target + Feierabend sunset chip or percentage
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            // Main worked net time
            Text(
                text = netTimeText,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 19.sp,
                    letterSpacing = (-0.5f).sp
                ),
                color = textColor
            )

            // Target subtitle
            if (targetText.isNotBlank()) {
                Text(
                    text = "von $targetText",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = textColor
                )
            }

            // Bottom chip: Feierabend prognosis OR percentage
            if (projectedEndTime != null && isClockRunning) {
                Spacer(modifier = Modifier.height(3.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ringColor.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_sunset),
                            contentDescription = null,
                            modifier = Modifier.size(11.dp),
                            tint = chipContentColor
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "~$projectedEndTime",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = chipContentColor
                        )
                    }
                }
            } else if (dailyGoalReached) {
                Spacer(modifier = Modifier.height(2.dp))
                val pct = (progress * 100).toInt()
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ringColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "$pct % ✓",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = chipContentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                    )
                }
            } else if (isClockRunning) {
                Spacer(modifier = Modifier.height(2.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ringColor.copy(alpha = 0.18f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(chipContentColor)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Läuft",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = chipContentColor
                        )
                    }
                }
            } else if (targetText.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                val pct = (progress * 100).toInt()
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ringColor.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "$pct %",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        ),
                        color = chipContentColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                    )
                }
            }
        }
    }
}
