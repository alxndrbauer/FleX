package com.flex.ui.settings.dialogs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flex.R
import com.flex.domain.model.AppIconVariant
import com.flex.domain.model.FederalState
import com.flex.domain.model.GaugeColorScheme
import com.flex.domain.model.Settings
import com.flex.domain.model.ThemeMode
import com.flex.ui.components.TimePickerDialog
import java.time.LocalTime
import kotlin.math.abs

enum class SettingsDialogType {
    THEME,
    GAUGE_COLOR,
    APP_ICON,
    DAILY_WORK_TIME,
    MONTHLY_WORK_TIME,
    DEFAULT_START_TIME,
    QUOTA,
    FLEXTIME,
    OVERTIME,
    VACATION,
    FEDERAL_STATE,
    BETA_OPT_IN,
    NO_UPDATE
}

@Composable
fun SettingsScreenDialogs(
    activeDialog: SettingsDialogType?,
    settings: Settings,
    themeMode: ThemeMode,
    gaugeColorScheme: GaugeColorScheme,
    appIconVariant: AppIconVariant,
    onDismiss: () -> Unit,
    onUpdateSettings: (Settings) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetGaugeColorScheme: (GaugeColorScheme) -> Unit,
    onSetAppIconVariant: (AppIconVariant) -> Unit,
    onSetBetaUpdatesEnabled: (Boolean) -> Unit,
    onUpdateFederalState: (FederalState) -> Unit
) {
    when (activeDialog) {
        SettingsDialogType.NO_UPDATE -> NoUpdateDialog(onDismiss = onDismiss)
        SettingsDialogType.BETA_OPT_IN -> BetaOptInDialog(
            onDismiss = onDismiss,
            onConfirm = {
                onSetBetaUpdatesEnabled(true)
                onDismiss()
            }
        )
        SettingsDialogType.FEDERAL_STATE -> FederalStateDialog(
            selectedState = settings.federalState,
            onSelect = { state ->
                onUpdateFederalState(state)
                onDismiss()
            },
            onDismiss = onDismiss
        )
        SettingsDialogType.THEME -> ThemeDialog(
            selectedMode = themeMode,
            onSelect = onSetThemeMode,
            onDismiss = onDismiss
        )
        SettingsDialogType.GAUGE_COLOR -> GaugeColorDialog(
            selectedScheme = gaugeColorScheme,
            onSelect = onSetGaugeColorScheme,
            onDismiss = onDismiss
        )
        SettingsDialogType.APP_ICON -> AppIconDialog(
            selectedVariant = appIconVariant,
            onSelect = onSetAppIconVariant,
            onDismiss = onDismiss
        )
        SettingsDialogType.DAILY_WORK_TIME -> WorkTimeDialog(
            title = "Tagesarbeitszeit",
            initialHours = settings.dailyWorkMinutes / 60,
            initialMinutes = settings.dailyWorkMinutes % 60,
            onDismiss = onDismiss,
            onSave = { h, m ->
                onUpdateSettings(settings.copy(dailyWorkMinutes = h * 60 + m))
                onDismiss()
            },
            maxHours = 24
        )
        SettingsDialogType.MONTHLY_WORK_TIME -> WorkTimeDialog(
            title = "Monatssoll",
            initialHours = settings.monthlyWorkMinutes / 60,
            initialMinutes = settings.monthlyWorkMinutes % 60,
            onDismiss = onDismiss,
            onSave = { h, m ->
                onUpdateSettings(settings.copy(monthlyWorkMinutes = h * 60 + m))
                onDismiss()
            },
            maxHours = 744
        )
        SettingsDialogType.DEFAULT_START_TIME -> TimePickerDialog(
            title = "Standard-Startzeit",
            initialHour = settings.defaultStartTime.hour,
            initialMinute = settings.defaultStartTime.minute,
            icon = Icons.Default.Schedule,
            iconTint = MaterialTheme.colorScheme.tertiary,
            onDismiss = onDismiss,
            onConfirm = { hour, minute ->
                onUpdateSettings(settings.copy(defaultStartTime = LocalTime.of(hour, minute)))
                onDismiss()
            }
        )
        SettingsDialogType.QUOTA -> QuotaDialog(
            initialPercent = settings.officeQuotaPercent,
            initialMinDays = settings.officeQuotaMinDays,
            onDismiss = onDismiss,
            onSave = { p, d ->
                onUpdateSettings(settings.copy(officeQuotaPercent = p, officeQuotaMinDays = d))
                onDismiss()
            }
        )
        SettingsDialogType.FLEXTIME -> {
            val absMinutes = abs(settings.initialFlextimeMinutes)
            BalanceDialog(
                title = "Gleitzeit-Anfangssaldo",
                icon = Icons.Default.SwapHoriz,
                initialSign = if (settings.initialFlextimeMinutes < 0) "-" else "+",
                initialHours = absMinutes / 60,
                initialMinutes = absMinutes % 60,
                onDismiss = onDismiss,
                onSave = { sign, h, m ->
                    val total = (h * 60 + m) * if (sign == "-") -1 else 1
                    onUpdateSettings(settings.copy(initialFlextimeMinutes = total))
                    onDismiss()
                }
            )
        }
        SettingsDialogType.OVERTIME -> {
            val absMinutes = abs(settings.initialOvertimeMinutes)
            BalanceDialog(
                title = "Überstunden-Anfangssaldo",
                icon = Icons.Default.Timer,
                initialSign = if (settings.initialOvertimeMinutes < 0) "-" else "+",
                initialHours = absMinutes / 60,
                initialMinutes = absMinutes % 60,
                onDismiss = onDismiss,
                onSave = { sign, h, m ->
                    val total = (h * 60 + m) * if (sign == "-") -1 else 1
                    onUpdateSettings(settings.copy(initialOvertimeMinutes = total))
                    onDismiss()
                }
            )
        }
        SettingsDialogType.VACATION -> VacationDialog(
            annual = settings.annualVacationDays,
            carryOver = settings.carryOverVacationDays,
            special = settings.specialVacationDays,
            onDismiss = onDismiss,
            onSave = { a, c, s ->
                onUpdateSettings(settings.copy(annualVacationDays = a, carryOverVacationDays = c, specialVacationDays = s))
                onDismiss()
            }
        )
        null -> Unit
    }
}

@Composable
internal fun DialogStepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
        contentColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
fun NoUpdateDialog(onDismiss: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kein Update verfügbar") },
        text = { Text("Du verwendest bereits die neueste Version.") },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            }) {
                Text("OK")
            }
        }
    )
}

@Composable
fun BetaOptInDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Beta-Updates aktivieren?") },
        text = {
            Text(
                "Du erhältst Vorabversionen vor dem regulären Release. " +
                    "Diese können instabile Änderungen enthalten. " +
                    "Du kannst Beta-Updates jederzeit wieder deaktivieren; " +
                    "der Wechsel zurück auf eine stabile Version erfolgt mit dem nächsten regulären Release."
            )
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onConfirm()
            }) {
                Text("Aktivieren")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
fun FederalStateDialog(
    selectedState: FederalState,
    onSelect: (FederalState) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary
                )
                Text(
                    text = "Bundesland",
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            LazyColumn {
                items(FederalState.entries) { state ->
                    ListItem(
                        modifier = Modifier.clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(state)
                        },
                        trailingContent = {
                            if (selectedState == state) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = "Ausgewählt",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    ) {
                        Text(state.displayName)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            }) {
                Text("Abbrechen")
            }
        }
    )
}

@Composable
fun ThemeDialog(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        ThemeMode.SYSTEM to "System",
        ThemeMode.LIGHT to "Hell",
        ThemeMode.DARK to "Dunkel",
        ThemeMode.AMOLED to "AMOLED"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Design",
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                options.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(mode)
                        },
                        selected = selectedMode == mode,
                        label = { Text(label) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            }) {
                Text("Schließen")
            }
        }
    )
}

@Composable
fun GaugeColorDialog(
    selectedScheme: GaugeColorScheme,
    onSelect: (GaugeColorScheme) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val options = listOf(
        GaugeColorScheme.THEME to "Design-Farben",
        GaugeColorScheme.CLASSIC_GREEN to "Klassisch grün"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ring-Farbe",
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEach { (scheme, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(scheme)
                            }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedScheme == scheme,
                            onClick = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Schließen")
            }
        }
    )
}

@Composable
fun AppIconDialog(
    selectedVariant: AppIconVariant,
    onSelect: (AppIconVariant) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "App-Symbol & Name",
                    modifier = Modifier.weight(1f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column {
                Text(
                    "Änderung wird nach kurzer Zeit im Launcher sichtbar",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppIconVariant.entries.forEach { variant ->
                        AppIconVariantItem(
                            variant = variant,
                            isSelected = selectedVariant == variant,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(variant)
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
            }) {
                Text("Schließen")
            }
        }
    )
}

@Composable
private fun AppIconVariant.foregroundRes() = when (this) {
    AppIconVariant.CLASSIC -> R.mipmap.ic_launcher_foreground
    AppIconVariant.VREMA -> R.mipmap.ic_launcher_vrema_foreground
}

private fun AppIconVariant.bgColor() = when (this) {
    AppIconVariant.CLASSIC -> Color(0xFF000000)
    AppIconVariant.VREMA -> Color(0xFF3DDC84)
}

@Composable
private fun AppIconVariantItem(variant: AppIconVariant, isSelected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Column(modifier = Modifier.clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(shape)
                .background(variant.bgColor())
                .then(
                    if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, shape) else Modifier
                )
        ) {
            Image(
                painter = painterResource(id = variant.foregroundRes()),
                contentDescription = variant.displayName,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            variant.appLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
        )
    }
}
