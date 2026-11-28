package com.flex.widget

import android.app.Activity
import android.content.Context
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flex.R
import com.flex.automation.WorkSessionCoordinator
import com.flex.domain.model.WorkLocation
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Shared action handler for quick-action dialog activities (widget & Quick Settings tile).
 */
class QuickActionsActionHandler @Inject constructor(
    private val workSessionCoordinator: WorkSessionCoordinator,
    private val flexWidgetDataProvider: FlexWidgetDataProvider
) {
    val widgetStateFlow: Flow<WidgetState>
        get() = flexWidgetDataProvider.getWidgetStateFlow()

    suspend fun handleLocationAction(
        @Suppress("UNUSED_PARAMETER") context: Context,
        state: WidgetState,
        targetLocation: WorkLocation
    ) {
        if (state.isClockRunning) {
            if (state.currentLocation != targetLocation) {
                workSessionCoordinator.switchLocation(targetLocation)
            }
        } else if (!state.isHoliday) {
            workSessionCoordinator.clockIn(targetLocation)
        }
    }

    suspend fun handlePauseResumeAction(
        @Suppress("UNUSED_PARAMETER") context: Context,
        isPaused: Boolean
    ) {
        if (isPaused) {
            workSessionCoordinator.resume()
        } else {
            workSessionCoordinator.pause()
        }
    }

    suspend fun handleStopAction(@Suppress("UNUSED_PARAMETER") context: Context) {
        workSessionCoordinator.clockOut()
    }
}

fun Activity.configureQuickActionWindowOnCreate() {
    setShowWhenLocked(true)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, 0, 0)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}

fun Activity.disableQuickActionCloseTransition() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, 0, 0)
    } else {
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}

@Composable
fun QuickActionsSheetContent(
    state: WidgetState?,
    onLocationClick: (WorkLocation) -> Unit,
    onPauseResumeClick: (isPaused: Boolean) -> Unit,
    onStopClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        if (state == null) {
            CircularProgressIndicator()
        } else {
            val isRunning = state.isClockRunning
            val isPaused = state.isPaused
            val isHolidayBlocked = !isRunning && !isPaused && state.isHoliday
            val canClockIn = isRunning || !state.isHoliday
            val isOffice = isRunning && state.currentLocation == WorkLocation.OFFICE
            val isHome = isRunning && state.currentLocation == WorkLocation.HOME_OFFICE

            Card(
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { /* Consume clicks to prevent dismissing dialog */ }
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Stempeln",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (isHolidayBlocked) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Feiertag — Stempeln nicht möglich",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    DialogActionItem(
                        iconRes = R.drawable.ic_widget_office,
                        title = if (isHome) "Zu Büro wechseln" else "Büro",
                        isActive = isOffice,
                        isEnabled = canClockIn,
                        onClick = { onLocationClick(WorkLocation.OFFICE) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    DialogActionItem(
                        iconRes = R.drawable.ic_widget_home,
                        title = if (isOffice) "Zu Home-Office wechseln" else "Home-Office",
                        isActive = isHome,
                        isEnabled = canClockIn,
                        onClick = { onLocationClick(WorkLocation.HOME_OFFICE) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val pauseResumeTitle = if (isPaused) "Weiterarbeiten" else "Pause"
                    val pauseResumeIcon = if (isPaused) R.drawable.ic_widget_play else R.drawable.ic_widget_pause
                    val pauseResumeEnabled = isRunning || isPaused

                    DialogActionItem(
                        iconRes = pauseResumeIcon,
                        title = pauseResumeTitle,
                        isActive = isPaused,
                        isEnabled = pauseResumeEnabled,
                        onClick = { onPauseResumeClick(isPaused) }
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    val stopEnabled = isRunning || isPaused
                    DialogActionItem(
                        iconRes = R.drawable.ic_widget_stop,
                        title = "Feierabend",
                        isActive = false,
                        isEnabled = stopEnabled,
                        isDestructive = true,
                        onClick = onStopClick
                    )
                }
            }
        }
    }
}

@Composable
private fun DialogActionItem(
    iconRes: Int,
    title: String,
    isActive: Boolean = false,
    isEnabled: Boolean = true,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    val contentColor = when {
        !isEnabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        isActive -> MaterialTheme.colorScheme.primary
        isDestructive && isEnabled -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurface
    }

    val backgroundColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }

    Surface(
        onClick = onClick,
        enabled = isEnabled,
        shape = RoundedCornerShape(16.dp),
        color = backgroundColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(id = iconRes),
                contentDescription = title,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )

            Spacer(modifier = Modifier.width(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = 16.sp,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )

            if (isActive) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    Text(
                        text = "Aktiv",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
