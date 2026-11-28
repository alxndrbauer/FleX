package com.flex.data.backup

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.documentfile.provider.DocumentFile
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import com.flex.support.TestDates
import com.flex.support.fixedClock
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import io.mockk.verify
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.LocalTime
import java.time.ZoneOffset

class BackupWorkerTest {

    private lateinit var appContext: Context
    private lateinit var contentResolver: ContentResolver
    private lateinit var workerParams: WorkerParameters
    private lateinit var backupRepository: BackupRepository
    private lateinit var backupPreferences: BackupPreferences
    private lateinit var dirUri: Uri
    private lateinit var fileUri: Uri
    private lateinit var docDir: DocumentFile
    private lateinit var createdFile: DocumentFile

    private val testClock = fixedClock(
        date = TestDates.FRIDAY,
        time = LocalTime.of(2, 0),
        zone = ZoneOffset.UTC
    )

    private lateinit var worker: BackupWorker

    @BeforeEach
    fun setUp() {
        appContext = mockk(relaxed = true)
        contentResolver = mockk(relaxed = true)
        workerParams = mockk(relaxed = true)
        backupRepository = mockk()
        backupPreferences = mockk(relaxed = true)
        dirUri = mockk()
        fileUri = mockk()
        docDir = mockk(relaxed = true)
        createdFile = mockk(relaxed = true)

        every { appContext.contentResolver } returns contentResolver
        every { createdFile.uri } returns fileUri

        mockkStatic(Uri::class)
        mockkStatic(DocumentFile::class)
        mockkStatic(Log::class)

        every { Uri.parse("content://backup/dir") } returns dirUri
        every { DocumentFile.fromTreeUri(appContext, dirUri) } returns docDir
        every { backupPreferences.autoBackupDirectoryUri } returns "content://backup/dir"
        every { backupPreferences.maxLocalBackups } returns 2
        every {
            docDir.createFile("application/json", "flex_backup_20261016_020000")
        } returns createdFile

        worker = BackupWorker(
            appContext = appContext,
            workerParams = workerParams,
            backupRepository = backupRepository,
            backupPreferences = backupPreferences,
            clock = testClock
        )
    }

    @AfterEach
    fun tearDown() {
        unmockkAll()
    }

    @Test
    fun `doWork deletes empty file, preserves timestamp and old backups, and retries when stream is null`() =
        runTest {
            val oldBackup1 = mockBackupFile("flex_backup_20261014_020000.json", 100L)
            val oldBackup2 = mockBackupFile("flex_backup_20261015_020000.json", 200L)
            val oldBackup3 = mockBackupFile("flex_backup_20261013_020000.json", 50L)
            every { docDir.listFiles() } returns arrayOf(oldBackup1, oldBackup2, oldBackup3)
            coEvery { backupRepository.createBackupJson() } returns "{}"
            every { contentResolver.openOutputStream(fileUri) } returns null

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.retry())
            verify(exactly = 1) { createdFile.delete() }
            verify(exactly = 0) { backupPreferences.lastBackupTimestamp = any() }
            verify(exactly = 0) { oldBackup1.delete() }
            verify(exactly = 0) { oldBackup2.delete() }
            verify(exactly = 0) { oldBackup3.delete() }
        }

    @Test
    fun `doWork rethrows CancellationException instead of returning retry`() = runTest {
        coEvery { backupRepository.createBackupJson() } throws CancellationException("cancelled")

        assertThrows<CancellationException> {
            worker.doWork()
        }
    }

    @Test
    fun `doWork logs exception and returns retry on non-cancellation exception`() = runTest {
        val error = IOException("disk full")
        coEvery { backupRepository.createBackupJson() } throws error

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        verify(atLeast = 1) { Log.e(any(), any(), error) }
    }

    @Test
    fun `doWork writes backup, updates timestamp, prunes old backups, and returns success`() = runTest {
        val out = ByteArrayOutputStream()
        val newest = mockBackupFile("flex_backup_20261016_020000.json", 300L)
        val middle = mockBackupFile("flex_backup_20261015_020000.json", 200L)
        val oldest = mockBackupFile("flex_backup_20261014_020000.json", 100L)

        coEvery { backupRepository.createBackupJson() } returns "{\"version\":1}"
        every { contentResolver.openOutputStream(fileUri) } returns out
        every { docDir.listFiles() } returns arrayOf(oldest, newest, middle)

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        assertThat(out.toString(Charsets.UTF_8.name())).isEqualTo("{\"version\":1}")
        verify(exactly = 1) { backupPreferences.lastBackupTimestamp = testClock.millis() }
        verify(exactly = 0) { newest.delete() }
        verify(exactly = 0) { middle.delete() }
        verify(exactly = 1) { oldest.delete() }
    }

    @Test
    fun `doWork deletes created file, preserves timestamp and old backups, and retries when write throws`() =
        runTest {
            val oldBackup = mockBackupFile("flex_backup_20261015_020000.json", 200L)
            val writeError = IOException("storage full mid-write")
            val failingStream = object : OutputStream() {
                override fun write(b: Int) {
                    throw writeError
                }

                override fun write(b: ByteArray, off: Int, len: Int) {
                    throw writeError
                }
            }
            every { docDir.listFiles() } returns arrayOf(oldBackup)
            coEvery { backupRepository.createBackupJson() } returns "{\"version\":1}"
            every { contentResolver.openOutputStream(fileUri) } returns failingStream

            val result = worker.doWork()

            assertThat(result).isEqualTo(ListenableWorker.Result.retry())
            verify(exactly = 1) { createdFile.delete() }
            verify(exactly = 0) { backupPreferences.lastBackupTimestamp = any() }
            verify(exactly = 0) { oldBackup.delete() }
            verify(atLeast = 1) { Log.e(any(), any(), writeError) }
        }

    @Test
    fun `doWork logs exception and returns retry when DocumentFile fromTreeUri throws`() = runTest {
        val securityError = SecurityException("tree permission revoked")
        every { DocumentFile.fromTreeUri(appContext, dirUri) } throws securityError

        val result = worker.doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.retry())
        verify(atLeast = 1) { Log.e(any(), any(), securityError) }
    }

    private fun mockBackupFile(name: String, lastModified: Long): DocumentFile {
        return mockk(relaxed = true) {
            every { this@mockk.name } returns name
            every { this@mockk.lastModified() } returns lastModified
        }
    }
}
