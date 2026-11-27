package com.flex.ui.home

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.flex.data.backup.BackupPreferences
import com.flex.domain.model.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * Checks runtime permissions, battery optimization, background restriction,
 * and SAF directory URI permissions required by active automation features.
 */
class PermissionStatusChecker @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val backupPreferences: BackupPreferences
) {
    fun checkIssues(settings: Settings): List<String> {
        fun granted(permission: String) =
            ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

        return buildList {
            if (settings.geofenceEnabled) {
                val bgOk = granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                if (!granted(Manifest.permission.ACCESS_FINE_LOCATION) || !bgOk) {
                    add("Geofencing")
                } else {
                    val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
                    if (powerManager != null &&
                        !powerManager.isIgnoringBatteryOptimizations(context.packageName)
                    ) {
                        add("Akku-Optimierung")
                    }
                    val activityManager =
                        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    if (activityManager?.isBackgroundRestricted == true) {
                        add("Hintergrund eingeschränkt")
                    }
                }
            }
            if (settings.wifiAutoStampEnabled && !granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
                add("WLAN-Stempel")
            }
            if (settings.calendarSyncEnabled && settings.calendarId != -1L &&
                (!granted(Manifest.permission.READ_CALENDAR) || !granted(Manifest.permission.WRITE_CALENDAR))
            ) {
                add("Kalender-Sync")
            }
            if (backupPreferences.isAutoBackupEnabled) {
                val dirUriString = backupPreferences.autoBackupDirectoryUri
                if (dirUriString != null) {
                    val hasPersistedPermission = context.contentResolver.persistedUriPermissions
                        .any { it.uri.toString() == dirUriString && it.isWritePermission }
                    if (!hasPersistedPermission) add("Auto-Backup")
                }
            }
        }
    }
}
