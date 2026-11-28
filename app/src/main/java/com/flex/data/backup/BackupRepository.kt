package com.flex.data.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonParseException
import com.flex.data.local.FlexDatabase
import com.flex.data.local.dao.QuotaRuleDao
import com.flex.data.local.dao.SettingsDao
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.dao.WorkTimeRuleDao
import com.flex.data.local.dao.YearClosingDao
import com.flex.di.IoDispatcher
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Objects
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepository @Inject constructor(
    private val database: FlexDatabase,
    private val workDayDao: WorkDayDao,
    private val timeBlockDao: TimeBlockDao,
    private val settingsDao: SettingsDao,
    private val quotaRuleDao: QuotaRuleDao,
    private val workTimeRuleDao: WorkTimeRuleDao,
    private val yearClosingDao: YearClosingDao,
    private val clock: Clock,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    suspend fun createBackupJson(): String = withContext(ioDispatcher) {
        val workDays = workDayDao.getAllWorkDays()
        val timeBlocks = timeBlockDao.getAllTimeBlocks()
        val settings = settingsDao.getSettingsSync()
        val quotaRules = quotaRuleDao.getAllRulesSync()
        val workTimeRules = workTimeRuleDao.getAllRulesSync()
        val yearClosings = yearClosingDao.getAllClosingsSync()

        val backupFile = BackupFile(
            version = 1,
            createdAt = Instant.now(clock)
                .atOffset(ZoneOffset.UTC)
                .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            data = BackupData(
                workDays = workDays,
                timeBlocks = timeBlocks,
                settings = settings,
                quotaRules = quotaRules,
                workTimeRules = workTimeRules,
                yearClosings = yearClosings
            )
        )

        gson.toJson(backupFile)
    }

    suspend fun exportToUri(contentResolver: ContentResolver, uri: Uri) = withContext(ioDispatcher) {
        val json = createBackupJson()
        val outputStream = contentResolver.openOutputStream(uri)
            ?: throw IOException("Could not open output stream")
        outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
    }

    suspend fun importFromUri(contentResolver: ContentResolver, uri: Uri, mode: ImportMode) =
        withContext(ioDispatcher) {
            val json = contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader().readText()
            } ?: throw IOException("Could not open input stream")

            val backupFile = parseAndValidateBackup(json)

            database.withTransaction {
                when (mode) {
                    ImportMode.REPLACE -> {
                        timeBlockDao.deleteAll()
                        workDayDao.deleteAll()
                        quotaRuleDao.deleteAll()
                        workTimeRuleDao.deleteAll()
                        yearClosingDao.deleteAll()

                        workDayDao.insertAll(backupFile.data.workDays)
                        timeBlockDao.insertAll(backupFile.data.timeBlocks)
                        backupFile.data.settings?.let { settingsDao.insert(it) }
                        quotaRuleDao.insertAll(backupFile.data.quotaRules)
                        workTimeRuleDao.insertAll(backupFile.data.workTimeRules)
                        backupFile.data.yearClosings?.let { yearClosingDao.insertAll(it) }
                    }
                    ImportMode.MERGE -> {
                        workDayDao.insertAll(backupFile.data.workDays)
                        timeBlockDao.insertAll(backupFile.data.timeBlocks)
                        backupFile.data.settings?.let { settingsDao.insert(it) }
                        quotaRuleDao.insertAll(backupFile.data.quotaRules)
                        workTimeRuleDao.insertAll(backupFile.data.workTimeRules)
                        backupFile.data.yearClosings?.let { yearClosingDao.insertAll(it) }
                    }
                }
            }
        }

    private fun parseAndValidateBackup(json: String): BackupFile {
        val backupFile = try {
            gson.fromJson(json, BackupFile::class.java)
        } catch (e: JsonParseException) {
            throw IOException("Invalid backup file", e)
        }

        val data = backupFile?.data
        val requiredFields: List<Any?> = data?.let {
            listOf(
                it.workDays,
                it.timeBlocks,
                it.quotaRules,
                it.workTimeRules
            )
        } ?: listOf(null)
        if (backupFile == null || requiredFields.any(Objects::isNull)) {
            throw IOException("Invalid backup file")
        }
        return backupFile
    }
}
