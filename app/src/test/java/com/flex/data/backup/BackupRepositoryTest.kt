package com.flex.data.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.room.withTransaction
import com.flex.data.local.FlexDatabase
import com.flex.data.local.dao.QuotaRuleDao
import com.flex.data.local.dao.SettingsDao
import com.flex.data.local.dao.TimeBlockDao
import com.flex.data.local.dao.WorkDayDao
import com.flex.data.local.dao.WorkTimeRuleDao
import com.flex.data.local.dao.YearClosingDao
import com.flex.data.local.entity.SettingsEntity
import com.flex.data.local.entity.WorkDayEntity
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalTime
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class BackupRepositoryTest {

    private lateinit var database: FlexDatabase
    private lateinit var workDayDao: WorkDayDao
    private lateinit var timeBlockDao: TimeBlockDao
    private lateinit var settingsDao: SettingsDao
    private lateinit var quotaRuleDao: QuotaRuleDao
    private lateinit var workTimeRuleDao: WorkTimeRuleDao
    private lateinit var yearClosingDao: YearClosingDao
    private lateinit var contentResolver: ContentResolver
    private lateinit var uri: Uri

    private val testClock = fixedClock(
        date = TestDates.FRIDAY,
        time = LocalTime.of(12, 0),
        zone = ZoneOffset.UTC
    )
    private val testDispatcher = StandardTestDispatcher()

    private lateinit var repository: BackupRepository

    @BeforeEach
    fun setUp() {
        database = mockk(relaxed = true)
        workDayDao = mockk(relaxed = true)
        timeBlockDao = mockk(relaxed = true)
        settingsDao = mockk(relaxed = true)
        quotaRuleDao = mockk(relaxed = true)
        workTimeRuleDao = mockk(relaxed = true)
        yearClosingDao = mockk(relaxed = true)
        contentResolver = mockk()
        uri = mockk()

        mockkStatic("androidx.room.RoomDatabaseKt")
        coEvery { database.withTransaction(any<suspend () -> Any?>()) } coAnswers {
            @Suppress("UNCHECKED_CAST")
            val block = secondArg<suspend () -> Any?>()
            block()
        }

        coEvery { workDayDao.getAllWorkDays() } returns emptyList()
        coEvery { timeBlockDao.getAllTimeBlocks() } returns emptyList()
        coEvery { settingsDao.getSettingsSync() } returns null
        coEvery { quotaRuleDao.getAllRulesSync() } returns emptyList()
        coEvery { workTimeRuleDao.getAllRulesSync() } returns emptyList()
        coEvery { yearClosingDao.getAllClosingsSync() } returns emptyList()

        repository = BackupRepository(
            database = database,
            workDayDao = workDayDao,
            timeBlockDao = timeBlockDao,
            settingsDao = settingsDao,
            quotaRuleDao = quotaRuleDao,
            workTimeRuleDao = workTimeRuleDao,
            yearClosingDao = yearClosingDao,
            clock = testClock,
            ioDispatcher = testDispatcher
        )
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `createBackupJson runs on injected ioDispatcher and formats createdAt from clock`() =
        runTest(testDispatcher) {
            val json = repository.createBackupJson()

            assertThat(json).contains("\"version\": 1")
            assertThat(json).contains(""" "createdAt": "2026-10-16T12:00:00Z" """.trim())
        }

    @Test
    fun `exportToUri throws IOException when openOutputStream returns null`() = runTest(testDispatcher) {
        every { contentResolver.openOutputStream(uri) } returns null

        assertThrows<IOException> {
            repository.exportToUri(contentResolver, uri)
        }
    }

    @Test
    fun `exportToUri writes UTF-8 backup JSON to stream`() = runTest(testDispatcher) {
        val outputStream = ByteArrayOutputStream()
        every { contentResolver.openOutputStream(uri) } returns outputStream

        repository.exportToUri(contentResolver, uri)

        val written = outputStream.toString(Charsets.UTF_8.name())
        assertThat(written).contains(""" "createdAt": "2026-10-16T12:00:00Z" """.trim())
    }

    @Test
    fun `importFromUri throws IOException when openInputStream returns null`() = runTest(testDispatcher) {
        every { contentResolver.openInputStream(uri) } returns null

        assertThrows<IOException> {
            repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)
        }
    }

    @Test
    fun `importFromUri throws IOException when input stream is empty`() = runTest(testDispatcher) {
        every { contentResolver.openInputStream(uri) } returns ByteArrayInputStream(ByteArray(0))

        assertThrows<IOException> {
            repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)
        }
    }

    @Test
    fun `importFromUri REPLACE clears tables and inserts backup entities`() = runTest(testDispatcher) {
        val day = WorkDayEntity(id = 1L, date = "2026-10-16", location = "OFFICE", dayType = "WORK")
        val settings = SettingsEntity(id = 1L, settingsYear = 2026)
        coEvery { workDayDao.getAllWorkDays() } returns listOf(day)
        coEvery { settingsDao.getSettingsSync() } returns settings

        val json = repository.createBackupJson()
        every { contentResolver.openInputStream(uri) } returns
            ByteArrayInputStream(json.toByteArray(Charsets.UTF_8))

        repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)

        coVerify(exactly = 1) { timeBlockDao.deleteAll() }
        coVerify(exactly = 1) { workDayDao.deleteAll() }
        coVerify(exactly = 1) { quotaRuleDao.deleteAll() }
        coVerify(exactly = 1) { workTimeRuleDao.deleteAll() }
        coVerify(exactly = 1) { yearClosingDao.deleteAll() }
        coVerify(exactly = 1) { workDayDao.insertAll(listOf(day)) }
        coVerify(exactly = 1) { settingsDao.insert(settings) }
    }

    @Test
    fun `importFromUri MERGE inserts entities without clearing existing data`() = runTest(testDispatcher) {
        val day = WorkDayEntity(id = 2L, date = "2026-10-15", location = "HOME_OFFICE", dayType = "WORK")
        coEvery { workDayDao.getAllWorkDays() } returns listOf(day)

        val json = repository.createBackupJson()
        every { contentResolver.openInputStream(uri) } returns
            ByteArrayInputStream(json.toByteArray(Charsets.UTF_8))

        repository.importFromUri(contentResolver, uri, ImportMode.MERGE)

        coVerify(exactly = 0) { workDayDao.deleteAll() }
        coVerify(exactly = 0) { timeBlockDao.deleteAll() }
        coVerify(exactly = 1) { workDayDao.insertAll(listOf(day)) }
    }

    @Test
    fun `importFromUri throws IOException before transaction on malformed JSON`() = runTest(testDispatcher) {
        every { contentResolver.openInputStream(uri) } returns
            ByteArrayInputStream("{not_json".toByteArray(Charsets.UTF_8))

        assertThrows<IOException> {
            repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)
        }

        coVerify(exactly = 0) { database.withTransaction(any<suspend () -> Any?>()) }
        coVerify(exactly = 0) { workDayDao.deleteAll() }
    }

    @Test
    fun `importFromUri throws IOException before transaction when backup data is null`() = runTest(testDispatcher) {
        every { contentResolver.openInputStream(uri) } returns
            ByteArrayInputStream("{}".toByteArray(Charsets.UTF_8))

        assertThrows<IOException> {
            repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)
        }

        coVerify(exactly = 0) { database.withTransaction(any<suspend () -> Any?>()) }
        coVerify(exactly = 0) { workDayDao.deleteAll() }
    }

    @Test
    fun `importFromUri throws IOException before transaction when backup data collections are null`() =
        runTest(testDispatcher) {
            val json = """{"version":1,"createdAt":"2026-10-16T12:00:00Z","data":{}}"""
            every { contentResolver.openInputStream(uri) } returns
                ByteArrayInputStream(json.toByteArray(Charsets.UTF_8))

            assertThrows<IOException> {
                repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)
            }

            coVerify(exactly = 0) { database.withTransaction(any<suspend () -> Any?>()) }
            coVerify(exactly = 0) { workDayDao.deleteAll() }
        }

    @Test
    fun `importFromUri succeeds when optional yearClosings is omitted in older backup JSON`() =
        runTest(testDispatcher) {
            val json = """
                {
                  "version": 1,
                  "createdAt": "2026-10-16T12:00:00Z",
                  "data": {
                    "workDays": [],
                    "timeBlocks": [],
                    "quotaRules": [],
                    "workTimeRules": []
                  }
                }
            """.trimIndent()
            every { contentResolver.openInputStream(uri) } returns
                ByteArrayInputStream(json.toByteArray(Charsets.UTF_8))

            repository.importFromUri(contentResolver, uri, ImportMode.REPLACE)

            coVerify(exactly = 1) { database.withTransaction(any<suspend () -> Any?>()) }
            coVerify(exactly = 0) { yearClosingDao.insertAll(any()) }
        }
}
