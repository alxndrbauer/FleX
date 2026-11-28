package com.flex.data.backup

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import java.time.Clock
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@HiltWorker
class BackupWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val backupRepository: BackupRepository,
    private val backupPreferences: BackupPreferences,
    private val clock: Clock
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val dirUriString = backupPreferences.autoBackupDirectoryUri
            ?: return Result.failure()

        var createdFile: DocumentFile? = null
        return try {
            val dirUri = Uri.parse(dirUriString)
            val docDir = DocumentFile.fromTreeUri(applicationContext, dirUri)
                ?: return Result.failure()

            val json = backupRepository.createBackupJson()

            val timestamp = LocalDateTime.now(clock).format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"))
            val file = docDir.createFile("application/json", "flex_backup_$timestamp")
                ?: return Result.retry()
            createdFile = file

            val outputStream = applicationContext.contentResolver.openOutputStream(file.uri)
            if (outputStream == null) {
                Log.w(TAG, "Failed to open output stream for backup file: ${file.uri}")
                runCatching { file.delete() }
                return Result.retry()
            }
            outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }

            backupPreferences.lastBackupTimestamp = clock.millis()

            // Keep only the N most recent backups
            val maxBackups = backupPreferences.maxLocalBackups
            val backupFiles = docDir.listFiles()
                .filter { it.name?.startsWith("flex_backup_") == true && it.name?.endsWith(".json") == true }
                .sortedByDescending { it.lastModified() }

            backupFiles.drop(maxBackups).forEach { it.delete() }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            runCatching { createdFile?.delete() }
            Log.e(TAG, "Auto backup failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "BackupWorker"
        const val WORK_NAME = "flex_auto_backup"
    }
}
