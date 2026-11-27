package com.flex.ui.home.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkLocation
import com.flex.ui.format.TimeFormatters
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import java.time.Duration
import java.time.LocalTime

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TimelineBlockItem(
    block: TimeBlock,
    isFirst: Boolean,
    isLast: Boolean,
    isWorkDayPlanned: Boolean = false,
    now: LocalTime = LocalTime.of(12, 0),
    onEdit: (TimeBlock) -> Unit,
    onDelete: (TimeBlock) -> Unit,
    onToggleLocation: (TimeBlock) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val isRunning = block.endTime == null
    val locationColor = when (block.location) {
        WorkLocation.OFFICE -> OfficeColor
        WorkLocation.HOME_OFFICE -> HomeOfficeColor
    }

    val startStr = block.startTime.format(TimeFormatters.TIME_HH_MM)
    val endStr = block.endTime?.format(TimeFormatters.TIME_HH_MM) ?: "laufend…"
    val timeRangeText = "$startStr – $endStr"

    val durationMinutes = if (block.endTime != null) {
        Duration.between(block.startTime, block.endTime).toMinutes().coerceAtLeast(0)
    } else {
        Duration.between(block.startTime, now).toMinutes().coerceAtLeast(0)
    }
    val dH = durationMinutes / 60
    val dM = durationMinutes % 60
    val durationText = if (dH > 0) "${dH}h ${dM}m" else "${dM}min"

    val infiniteTransition = rememberInfiniteTransition(label = "pulse_block")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(850, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )

    Column {
        // Start cap: horizontal tick and connection above first item
        if (isFirst) {
            Row {
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(10.dp)
                        .drawBehind {
                            val cx = size.width / 2
                            val capHalf = 5.dp.toPx()
                            val railColor = locationColor.copy(alpha = 0.3f)
                            drawLine(
                                color = railColor,
                                start = Offset(cx - capHalf, 3.dp.toPx()),
                                end = Offset(cx + capHalf, 3.dp.toPx()),
                                strokeWidth = 2.dp.toPx()
                            )
                            drawLine(
                                color = railColor,
                                start = Offset(cx, 3.dp.toPx()),
                                end = Offset(cx, size.height),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                )
            }
        }

        // Card row: Timeline node with icon on left + M3 card on right
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            verticalAlignment = Alignment.Top
        ) {
            // Left: Timeline Rail
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2
                    val nodeCenterY = size.height / 2
                    val nodeRadius = 14.dp.toPx()
                    val strokeW = 2.dp.toPx()
                    val railColor = locationColor.copy(alpha = 0.3f)

                    // Line from top to node
                    drawLine(
                        color = railColor,
                        start = Offset(cx, 0f),
                        end = Offset(cx, nodeCenterY - nodeRadius),
                        strokeWidth = strokeW
                    )

                    // Line from node to bottom
                    drawLine(
                        color = railColor,
                        start = Offset(cx, nodeCenterY + nodeRadius),
                        end = Offset(cx, size.height),
                        strokeWidth = strokeW
                    )
                }

                // Node Circle with location icon
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(locationColor.copy(alpha = if (isRunning) 0.22f else 0.12f))
                        .border(
                            width = if (isRunning) 2.dp else 1.5.dp,
                            color = if (isRunning) locationColor.copy(alpha = pulseAlpha) else locationColor,
                            shape = CircleShape
                        )
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLocation(block)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (block.location == WorkLocation.OFFICE) Icons.Default.Business else Icons.Default.Home,
                        contentDescription = null,
                        tint = locationColor,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Right: Content Card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .combinedClickable(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLocation(block)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEdit(block)
                        }
                    ),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isRunning) MaterialTheme.colorScheme.surfaceContainerHigh
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = if (isRunning) BorderStroke(1.5.dp, locationColor.copy(alpha = 0.55f))
                else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    // Top Row: Time range + Live/Duration Badge
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = timeRangeText,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (isRunning) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = locationColor.copy(alpha = 0.16f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(locationColor.copy(alpha = pulseAlpha))
                                    )
                                    Text(
                                        text = "LIVE • $durationText",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = locationColor
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest
                            ) {
                                Text(
                                    text = durationText,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Bottom Row: Badges on left, Actions on right
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Badges
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (block.isDuration) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Timer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "Gesamtzeit",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            if (isWorkDayPlanned) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = "Geplant",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        // Action buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onEdit(block)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Bearbeiten",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    onDelete(block)
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Löschen",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gap connector (between items) or end cap (last item)
        Row {
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(14.dp)
                    .drawBehind {
                        val cx = size.width / 2
                        val railColor = locationColor.copy(alpha = 0.3f)
                        if (!isLast) {
                            drawLine(
                                color = railColor,
                                start = Offset(cx, 0f),
                                end = Offset(cx, size.height),
                                strokeWidth = 2.dp.toPx()
                            )
                        } else {
                            val capHalf = 5.dp.toPx()
                            drawLine(
                                color = railColor,
                                start = Offset(cx, 0f),
                                end = Offset(cx, size.height * 0.7f),
                                strokeWidth = 2.dp.toPx()
                            )
                            drawLine(
                                color = railColor,
                                start = Offset(cx - capHalf, size.height * 0.7f),
                                end = Offset(cx + capHalf, size.height * 0.7f),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    }
            )
        }
    }
}
