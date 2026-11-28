package com.flex.ui.settings

import android.content.ContentResolver
import android.net.Uri
import com.flex.ui.settings.dialogs.clampWorkTimeMinutes
import com.flex.ui.settings.dialogs.isValidWorkTime
import com.flex.ui.settings.dialogs.isValidWorkTimeRuleDaily
import com.flex.ui.settings.dialogs.isValidWorkTimeRuleMonthly
import com.flex.ui.settings.dialogs.parseCalendarSyncTypes
import com.google.common.truth.Truth.assertThat
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsValidationAndExportTest {

    @Test
    fun `writeIcsContentToUri dispatches on ioDispatcher and writes UTF-8 content`() = runTest {
        val contentResolver = mockk<ContentResolver>()
        val uri = mockk<Uri>()
        val output = ByteArrayOutputStream()
        var ranOnIo = false
        val trackingIo = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                ranOnIo = true
                try {
                    block.run()
                } finally {
                    ranOnIo = false
                }
            }
        }
        every { contentResolver.openOutputStream(uri) } answers {
            assertThat(ranOnIo).isTrue()
            output
        }

        writeIcsContentToUri(contentResolver, uri, "BEGIN:VCALENDAR\nEND:VCALENDAR", trackingIo)

        assertThat(output.toString(Charsets.UTF_8.name())).isEqualTo("BEGIN:VCALENDAR\nEND:VCALENDAR")
    }

    @Test
    fun `writeIcsContentToUri throws IOException when openOutputStream returns null`() = runTest {
        val contentResolver = mockk<ContentResolver>()
        val uri = mockk<Uri>()
        every { contentResolver.openOutputStream(uri) } returns null

        assertThrows<IOException> {
            writeIcsContentToUri(contentResolver, uri, "BEGIN:VCALENDAR")
        }
    }

    @Test
    fun `geofence coordinate validators accept valid finite ranges and reject invalid or zero pair`() {
        assertThat(parseValidLatitude("-90.0")).isEqualTo(-90.0)
        assertThat(parseValidLatitude("90")).isEqualTo(90.0)
        assertThat(parseValidLatitude("48,137154")).isWithin(0.000001).of(48.137154)
        assertThat(parseValidLongitude("-180.0")).isEqualTo(-180.0)
        assertThat(parseValidLongitude("180")).isEqualTo(180.0)
        assertThat(parseValidLongitude("11.576124")).isWithin(0.000001).of(11.576124)

        listOf("", "abc", "NaN", "Infinity", "-Infinity", "-90.001", "90.1").forEach { badLat ->
            assertThat(parseValidLatitude(badLat)).isNull()
        }
        listOf("", "abc", "NaN", "Infinity", "-Infinity", "-180.1", "180.1").forEach { badLon ->
            assertThat(parseValidLongitude(badLon)).isNull()
        }

        assertThat(parseValidCoordinates("0.0", "0.0")).isNull()
        assertThat(parseValidCoordinates("0", "0")).isNull()
        assertThat(parseValidCoordinates("abc", "11.5")).isNull()
        assertThat(parseValidCoordinates("48.137", "999")).isNull()
        assertThat(parseValidCoordinates("48.137", "11.576")).isEqualTo(48.137 to 11.576)
    }

    @Test
    fun `WorkTimeDialog validation enforces positive totalMinutes and maxHours upper bound`() {
        assertThat(isValidWorkTime("0", "0", maxHours = 24)).isFalse()
        assertThat(isValidWorkTime("0", "1", maxHours = 24)).isTrue()
        assertThat(isValidWorkTime("24", "0", maxHours = 24)).isTrue()
        assertThat(isValidWorkTime("24", "1", maxHours = 24)).isFalse()
        assertThat(isValidWorkTime("25", "0", maxHours = 24)).isFalse()

        assertThat(isValidWorkTime("0", "0", maxHours = 744)).isFalse()
        assertThat(isValidWorkTime("744", "0", maxHours = 744)).isTrue()
        assertThat(isValidWorkTime("744", "1", maxHours = 744)).isFalse()

        assertThat(clampWorkTimeMinutes(0, maxHours = 24)).isEqualTo(1)
        assertThat(clampWorkTimeMinutes(-15, maxHours = 24)).isEqualTo(1)
        assertThat(clampWorkTimeMinutes(25 * 60, maxHours = 24)).isEqualTo(24 * 60)
        assertThat(clampWorkTimeMinutes(800 * 60, maxHours = 744)).isEqualTo(744 * 60)
    }

    @Test
    fun `WorkTimeRuleDialog validators reject durations over 24h daily and 744h monthly`() {
        assertThat(isValidWorkTimeRuleDaily(0, 0)).isFalse()
        assertThat(isValidWorkTimeRuleDaily(8, 0)).isTrue()
        assertThat(isValidWorkTimeRuleDaily(24, 0)).isTrue()
        assertThat(isValidWorkTimeRuleDaily(24, 1)).isFalse()
        assertThat(isValidWorkTimeRuleDaily(24, 30)).isFalse()
        assertThat(isValidWorkTimeRuleDaily(25, 0)).isFalse()

        assertThat(isValidWorkTimeRuleMonthly(0, 0)).isFalse()
        assertThat(isValidWorkTimeRuleMonthly(160, 0)).isTrue()
        assertThat(isValidWorkTimeRuleMonthly(744, 0)).isTrue()
        assertThat(isValidWorkTimeRuleMonthly(744, 1)).isFalse()
        assertThat(isValidWorkTimeRuleMonthly(745, 0)).isFalse()
    }

    @Test
    fun `parseCalendarSyncTypes filters out empty tokens`() {
        assertThat(parseCalendarSyncTypes("")).isEmpty()
        assertThat(parseCalendarSyncTypes(" ,  ")).isEmpty()
        assertThat(parseCalendarSyncTypes("WORK, VACATION")).containsExactly("WORK", "VACATION")
    }

    @Test
    fun `resolveGeofenceEnableState keeps switch disabled when coordinates are missing or zero`() {
        val blankResult = resolveGeofenceEnableState(
            latText = "",
            lonText = "",
            radiusText = "150",
            fallbackCoords = 0.0 to 0.0,
            fallbackRadiusMeters = 150f
        )
        assertThat(blankResult.enabled).isFalse()
        assertThat(blankResult.coordinates).isNull()
        assertThat(blankResult.showCoordinateError).isTrue()

        val zeroResult = resolveGeofenceEnableState(
            latText = "0.0",
            lonText = "0.0",
            radiusText = "200",
            fallbackCoords = 0.0 to 0.0,
            fallbackRadiusMeters = 150f
        )
        assertThat(zeroResult.enabled).isFalse()
        assertThat(zeroResult.coordinates).isNull()
        assertThat(zeroResult.showCoordinateError).isTrue()

        val invalidResult = resolveGeofenceEnableState(
            latText = "91.0",
            lonText = "11.5",
            radiusText = "200",
            fallbackCoords = 0.0 to 0.0,
            fallbackRadiusMeters = 150f
        )
        assertThat(invalidResult.enabled).isFalse()
        assertThat(invalidResult.coordinates).isNull()
        assertThat(invalidResult.showCoordinateError).isTrue()
    }

    @Test
    fun `resolveGeofenceEnableState enables switch with valid input or valid saved fallback`() {
        val inputResult = resolveGeofenceEnableState(
            latText = "48,137154",
            lonText = "11,576124",
            radiusText = "250,5",
            fallbackCoords = 0.0 to 0.0,
            fallbackRadiusMeters = 150f
        )
        assertThat(inputResult.enabled).isTrue()
        assertThat(inputResult.coordinates).isEqualTo(48.137154 to 11.576124)
        assertThat(inputResult.radiusMeters).isEqualTo(250.5f)
        assertThat(inputResult.showCoordinateError).isFalse()

        val fallbackResult = resolveGeofenceEnableState(
            latText = "",
            lonText = "",
            radiusText = "invalid",
            fallbackCoords = 48.137154 to 11.576124,
            fallbackRadiusMeters = 150f
        )
        assertThat(fallbackResult.enabled).isTrue()
        assertThat(fallbackResult.coordinates).isEqualTo(48.137154 to 11.576124)
        assertThat(fallbackResult.radiusMeters).isEqualTo(150f)
        assertThat(fallbackResult.showCoordinateError).isFalse()
    }
}
