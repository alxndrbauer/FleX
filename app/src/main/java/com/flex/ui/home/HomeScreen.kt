package com.flex.ui.home

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import com.flex.ui.components.glowBorder
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import com.flex.ui.navigation.LocalFloatingNavVisible
import androidx.compose.ui.graphics.graphicsLayer
import com.flex.ui.home.components.CircularWorkGauge
import com.flex.ui.home.components.HeroCard
import com.flex.ui.home.components.TimelineBlockItem
import com.flex.ui.home.dialogs.EditTimeBlockDialog
import com.flex.ui.home.dialogs.ManualTimeEntryDialog
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Commute
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlin.math.roundToLong
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.flex.R
import com.flex.domain.model.BreakViolationType
import com.flex.domain.model.DayType
import com.flex.domain.model.FlextimeBalance
import com.flex.domain.model.ProjectedEndTime
import com.flex.domain.model.PublicHolidays
import com.flex.domain.model.TimeBlock
import com.flex.domain.model.WorkLocation
import com.flex.domain.usecase.CheckTimeBlockOverlapUseCase
import com.flex.ui.yearchange.YearChangeDialog
import com.flex.ui.yearchange.YearChangeViewModel
import com.flex.ui.components.EmptyStateView
import com.flex.ui.components.FlexSnackbarHost
import com.flex.ui.components.InfoTooltip
import com.flex.ui.components.OfficeQuotaCard
import com.flex.ui.components.TOOLTIP_FLEXTIME
import com.flex.ui.components.TOOLTIP_FLEXTIME_TITLE
import com.flex.ui.components.TOOLTIP_OFFICE_QUOTA
import com.flex.ui.components.TOOLTIP_OFFICE_QUOTA_TITLE
import com.flex.ui.components.formatTimeInput
import com.flex.ui.format.TimeFormatters
import com.flex.ui.model.DayTypeUi
import com.flex.ui.model.toUi
import com.flex.ui.theme.BusinessTripColor
import com.flex.ui.theme.FlexDayColor
import com.flex.ui.theme.HomeOfficeColor
import com.flex.ui.theme.OfficeColor
import com.flex.ui.theme.OvertimeDayColor
import com.flex.ui.theme.PublicHolidayColor
import com.flex.ui.theme.SaturdayBonusColor
import com.flex.ui.theme.SickDayColor
import com.flex.ui.theme.SpecialVacationColor
import com.flex.ui.theme.VacationColor
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

// The black/white luminance cutoff keeps the opaque category fills above WCAG AA 4.5:1.
internal fun dayTypeSaveButtonContentColor(backgroundColor: Color): Color =
    if (backgroundColor.luminance() > 0.179f) Color.Black else Color.White

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToAbout: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
    yearChangeViewModel: YearChangeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val remaining by viewModel.remainingMinutes.collectAsStateWithLifecycle()
    val yearChangeState by yearChangeViewModel.uiState.collectAsStateWithLifecycle()
    val whatsNewVersion by viewModel.whatsNewEvent.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current
    var showManualEntry by remember { mutableStateOf(false) }
    var editingBlock by remember { mutableStateOf<TimeBlock?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
                yearChangeViewModel.refreshDateCheck()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.undoEvent.collect { event ->
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = event.message,
                    actionLabel = "Rückgängig",
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) event.undoAction()
            }
        }
    }

    LaunchedEffect(whatsNewVersion) {
        val versionName = whatsNewVersion ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Aktualisiert auf v$versionName",
            actionLabel = "Was ist neu?",
            duration = SnackbarDuration.Long
        )
        viewModel.markWhatsNewSeen()
        if (result == SnackbarResult.ActionPerformed) onNavigateToAbout()
    }

    val isToday = state.selectedDate == state.today
    val holidayName = PublicHolidays.getHolidayName(state.selectedDate)
    val isWorkDay = state.selectedDayType in listOf(DayType.WORK, DayType.SATURDAY_BONUS, DayType.BUSINESS_TRIP)

    val listState = rememberLazyListState()
    val heroItemIndex = if (state.permissionIssues.isNotEmpty()) 1 else 0
    val isHeroScrolledOutOfView by remember(heroItemIndex) {
        derivedStateOf {
            listState.firstVisibleItemIndex > heroItemIndex ||
                (listState.firstVisibleItemIndex == heroItemIndex && listState.firstVisibleItemScrollOffset > 240)
        }
    }

    val isNavVisible = LocalFloatingNavVisible.current
    val hasActiveSnackbar = snackbarHostState.currentSnackbarData != null
    val fabBottomPadding by animateDpAsState(
        targetValue = when {
            hasActiveSnackbar && isNavVisible -> 156.dp
            hasActiveSnackbar && !isNavVisible -> 84.dp
            isNavVisible -> 76.dp
            else -> 16.dp
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "fab_bottom_padding"
    )

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { FlexSnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = isToday && isHeroScrolledOutOfView && holidayName == null && isWorkDay,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut(tween(150)) + fadeOut()
            ) {
                val fabContainerColor by animateColorAsState(
                    targetValue = if (state.isClockRunning) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.primaryContainer,
                    animationSpec = tween(300),
                    label = "fab_container_color"
                )
                val fabContentColor by animateColorAsState(
                    targetValue = if (state.isClockRunning) MaterialTheme.colorScheme.onErrorContainer
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                    animationSpec = tween(300),
                    label = "fab_content_color"
                )
                val fabScale by animateFloatAsState(
                    targetValue = if (state.isClockRunning) 1.05f else 1.0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMedium
                    ),
                    label = "fab_scale"
                )

                FloatingActionButton(
                    onClick = {
                        if (state.isClockRunning) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.clockOut()
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            viewModel.clockIn()
                        }
                    },
                    containerColor = fabContainerColor,
                    contentColor = fabContentColor,
                    shape = CircleShape,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = fabBottomPadding)
                        .graphicsLayer {
                            scaleX = fabScale
                            scaleY = fabScale
                        }
                ) {
                    Crossfade(
                        targetState = state.isClockRunning,
                        animationSpec = tween(250),
                        label = "fab_icon_crossfade"
                    ) { isRunning ->
                        Icon(
                            imageVector = if (isRunning) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = if (isRunning) "Ausstempeln" else "Einstempeln",
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        var showDatePicker by remember { mutableStateOf(false) }

        if (showDatePicker) {
            val initialMillis = state.selectedDate
                .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            viewModel.navigateToDate(
                                Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                            )
                        }
                        showDatePicker = false
                    }) { Text("OK") }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) { Text("Abbrechen") }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            // Day navigation header — fixed at the top, consistent with Month & Planning
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.goToPreviousDay() }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = "Vorheriger Tag")
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { showDatePicker = true }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (isToday) "Heute" else state.selectedDate.format(TimeFormatters.WEEKDAY_FULL_DE),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        if (!isToday) {
                            val todayButtonShape = RoundedCornerShape(50)
                            Row(
                                modifier = Modifier
                                    .clip(todayButtonShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                                        todayButtonShape
                                    )
                                    .clickable(role = Role.Button) { viewModel.goToToday() }
                                    .padding(horizontal = 7.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Heute",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Text(
                        text = state.selectedDate.format(TimeFormatters.DATE_D_MMMM_YYYY),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
                IconButton(onClick = { viewModel.goToNextDay() }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = "Nächster Tag")
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(
                    top = 8.dp,
                    bottom = 120.dp
                )
            ) {
                // Permission warning card
                if (state.permissionIssues.isNotEmpty()) {
                    item {
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.elevatedCardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Berechtigungen fehlen",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        state.permissionIssues.joinToString(", "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                                TextButton(onClick = onNavigateToSettings) {
                                    Text(
                                        "Einstellungen",
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Hero card
                item {
                    HeroCard(
                        state = state,
                        remaining = remaining,
                        isToday = isToday,
                        onLocationChange = { viewModel.setLocation(it) },
                        onSelectDayType = { viewModel.setDayType(it) },
                        onSaveDayType = { viewModel.saveDayType(it) },
                        onDeleteDay = { viewModel.deleteDay() },
                        onManualEntryClick = { showManualEntry = true },
                        onClockToggle = {
                            if (state.isClockRunning) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                viewModel.clockOut()
                            } else {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                viewModel.clockIn()
                            }
                        }
                    )
                }

            // Holiday card
            if (holidayName != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = PublicHolidayColor.copy(alpha = 0.15f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Feiertag",
                                style = MaterialTheme.typography.labelMedium,
                                color = PublicHolidayColor
                            )
                            Text(
                                text = holidayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = PublicHolidayColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "An Feiertagen sind keine Einträge möglich.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Saturday bonus info banner
            if (state.selectedDayType == DayType.SATURDAY_BONUS) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = SaturdayBonusColor.copy(alpha = 0.12f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Samstag+",
                                style = MaterialTheme.typography.labelMedium,
                                color = SaturdayBonusColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Samstagsarbeit: Jede geleistete Stunde wird + 50% auf das Überstundenkonto angerechnet.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val netMinutes = state.dayWorkTime.netMinutes
                            if (netMinutes > 0) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Netto: ${TimeFormatters.formatWorkTime(netMinutes, omitZeroHours = true)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Überstunden-Gutschrift (50 %): ${TimeFormatters.formatWorkTime((netMinutes * 0.5).roundToLong(), omitZeroHours = true)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SaturdayBonusColor
                                )
                            }
                        }
                    }
                }
            }

            // Compact quota card
            item {
                CompactQuotaCard(state = state)
            }

            // Time blocks list
            if (state.timeBlocks.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Zeitblöcke",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val totalNetMinutes = state.dayWorkTime.netMinutes
                            val tH = totalNetMinutes / 60
                            val tM = totalNetMinutes % 60
                            val timeSummary = if (tH > 0) "${tH}h ${tM}m" else "${tM}min"
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = "${state.timeBlocks.size} ${if (state.timeBlocks.size == 1) "Block" else "Blöcke"} • $timeSummary",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                showManualEntry = true
                            },
                            enabled = holidayName == null,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Eintragen",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                item {
                    Column {
                        state.timeBlocks.forEachIndexed { index, block ->
                            TimelineBlockItem(
                                block = block,
                                isFirst = index == 0,
                                isLast = index == state.timeBlocks.lastIndex,
                                isWorkDayPlanned = state.workDay?.isPlanned == true,
                                now = state.now,
                                onEdit = { editingBlock = it },
                                onDelete = { viewModel.deleteTimeBlock(it) },
                                onToggleLocation = { viewModel.toggleTimeBlockLocation(it) }
                            )
                        }
                    }
                }
            } else if (run {
                val currentWorkDay = state.workDay
                val nonWorkDayTypes = setOf(
                    DayType.VACATION, DayType.SPECIAL_VACATION,
                    DayType.FLEX_DAY, DayType.SICK_DAY, DayType.OVERTIME_DAY
                )
                state.selectedDayType in nonWorkDayTypes || (currentWorkDay != null && currentWorkDay.dayType in nonWorkDayTypes)
            }) {
                item {
                    val currentWorkDay = state.workDay
                    val nonWorkDayTypes = setOf(
                        DayType.VACATION, DayType.SPECIAL_VACATION,
                        DayType.FLEX_DAY, DayType.SICK_DAY, DayType.OVERTIME_DAY
                    )
                    val activeType = if (state.selectedDayType in nonWorkDayTypes) {
                        state.selectedDayType
                    } else if (currentWorkDay != null && currentWorkDay.dayType in nonWorkDayTypes) {
                        currentWorkDay.dayType
                    } else {
                        state.selectedDayType
                    }
                    val isSaved = currentWorkDay != null && currentWorkDay.dayType == activeType && !currentWorkDay.isPlanned
                    val activeUi = activeType.toUi()
                    val typeLabel = if (activeType == DayType.OVERTIME_DAY) activeUi.pickerLabel else activeUi.label
                    val typeIcon = activeUi.icon
                    val typeColor = if (activeType == DayType.WORK) MaterialTheme.colorScheme.primary else activeUi.accentColor
                    val desc = if (isSaved) {
                        if (!activeUi.isWorkType || activeType == DayType.SATURDAY_BONUS) activeUi.description else ""
                    } else if (currentWorkDay?.isPlanned == true) {
                        "Für diesen Tag ist $typeLabel geplant."
                    } else {
                        "Als $typeLabel ausgewählt. Klicke auf 'Eintragen' zum Speichern."
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = typeColor.copy(alpha = 0.12f)
                        ),
                        border = BorderStroke(1.dp, typeColor.copy(alpha = 0.3f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(typeColor.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = typeIcon,
                                        contentDescription = null,
                                        tint = typeColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = typeLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = typeColor
                                    )
                                    Text(
                                        text = desc,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (activeType == DayType.OVERTIME_DAY) {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Aufgewendet: ${TimeFormatters.formatWorkTime(state.overtimeDayUsedMinutes, omitZeroHours = true)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Verbleibendes Überstunden-Guthaben: ${TimeFormatters.formatFlextimeBalance(state.overtimeDayRemainingMinutes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!isSaved) {
                                Button(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        viewModel.saveDayType(activeType)
                                    },
                                    enabled = holidayName == null,
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = typeColor,
                                        contentColor = dayTypeSaveButtonContentColor(typeColor)
                                    )
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Als $typeLabel eintragen", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                        viewModel.deleteDay()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Eintrag löschen", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    EmptyStateView(
                        icon = Icons.Default.Schedule,
                        title = "Keine Zeitblöcke vorhanden",
                        description = if (isToday) "Starte die Zeiterfassung mit dem Stempel-Button oder trage Zeiten manuell nach."
                            else "Für diesen Tag wurden noch keine Arbeitszeiten erfasst.",
                        actionLabel = "Zeit manuell eintragen",
                        actionEnabled = holidayName == null,
                        onAction = { showManualEntry = true }
                    )
                }
            }
        }
    }
}

    // Year change dialog (automatic on new year)
    if (yearChangeState.showDialog) {
        YearChangeDialog(
            state = yearChangeState,
            onDismiss = { yearChangeViewModel.dismiss() },
            onConfirm = { carryOver, annual ->
                yearChangeViewModel.applyYearChange(carryOver, annual)
            }
        )
    }

    // Manual entry dialog
    if (showManualEntry) {
        val isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP
        val defaultMinutes = if (state.dailyTargetMinutes > 0) state.dailyTargetMinutes else state.settings.dailyWorkMinutes
        ManualTimeEntryDialog(
            dailyWorkMinutes = defaultMinutes,
            selectedLocation = if (isBusinessTrip) WorkLocation.OFFICE else state.selectedLocation,
            defaultStartTime = state.settings.defaultStartTime,
            existingBlocks = state.timeBlocks,
            isBusinessTrip = isBusinessTrip,
            onDismiss = { showManualEntry = false },
            onConfirmStartEnd = { start, end, location ->
                viewModel.saveManualEntry(start, end, if (isBusinessTrip) WorkLocation.OFFICE else location)
                showManualEntry = false
            },
            onConfirmDuration = { totalMinutes, location ->
                viewModel.saveDurationEntry(totalMinutes, if (isBusinessTrip) WorkLocation.OFFICE else location)
                showManualEntry = false
            }
        )
    }

    // Edit time block dialog
    editingBlock?.let { block ->
        val isBusinessTrip = state.selectedDayType == DayType.BUSINESS_TRIP
        EditTimeBlockDialog(
            block = block,
            existingBlocks = state.timeBlocks,
            isBusinessTrip = isBusinessTrip,
            onDismiss = { editingBlock = null },
            onSave = { startTime, endTime, location, isDuration ->
                viewModel.updateTimeBlock(block, startTime, endTime, if (isBusinessTrip) WorkLocation.OFFICE else location, isDuration)
                editingBlock = null
            },
            onDelete = {
                viewModel.deleteTimeBlock(block)
                editingBlock = null
            },
            onBook = if (state.workDay?.isPlanned == true) ({ startTime, endTime, location, isDuration ->
                viewModel.bookTimeBlock(block, startTime, endTime, if (isBusinessTrip) WorkLocation.OFFICE else location, isDuration)
                editingBlock = null
            }) else null
        )
    }
}

@Composable
private fun CompactQuotaCard(state: HomeUiState) {
    val quota = state.quotaStatus

    // Today is excluded from quota calc when it has no completed blocks yet (only running block).
    // Add a +1 live bonus day when clocked in as OFFICE before any clock-out.
    val todayHasNoCompletedBlock = state.timeBlocks.none { it.endTime != null }
    val liveOfficeDelta = if (state.liveFlextimeDelta > 0 && state.selectedLocation == WorkLocation.OFFICE)
        state.liveFlextimeDelta else 0L
    val liveOfficeDayBonus = if (liveOfficeDelta > 0 && todayHasNoCompletedBlock) 1 else 0
    val liveOfficeMin = state.officeMinutes + liveOfficeDelta
    val fixedTarget = if (state.effectiveQuotaPercent > 0)
        state.requiredOfficeMinutes * 100.0 / state.effectiveQuotaPercent else 0.0
    val livePercent = if (fixedTarget > 0) liveOfficeMin.toDouble() / fixedTarget * 100 else 0.0

    val currentPct = if (liveOfficeDelta > 0) livePercent else quota.officePercent
    val isMet = currentPct >= state.effectiveQuotaPercent || quota.quotaMet
    val displayDays = quota.officeDays + liveOfficeDayBonus
    val requiredDays = state.effectiveQuotaMinDays
    val currentOfficeMinutes = if (liveOfficeDelta > 0) liveOfficeMin else state.officeMinutes

    OfficeQuotaCard(
        officePercent = currentPct,
        targetPercent = state.effectiveQuotaPercent,
        isMet = isMet,
        officeDays = displayDays,
        requiredDays = requiredDays,
        officeMinutes = currentOfficeMinutes,
        requiredOfficeMinutes = state.requiredOfficeMinutes,
        isLive = liveOfficeDelta > 0
    )
}
