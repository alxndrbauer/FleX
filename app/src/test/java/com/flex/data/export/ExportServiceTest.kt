package com.flex.data.export

import android.content.ContentResolver
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import com.flex.domain.model.DayType
import com.flex.domain.model.ExportBlockRow
import com.flex.domain.model.ExportData
import com.flex.domain.model.ExportDayRow
import com.flex.domain.model.Settings
import com.flex.domain.model.WorkLocation
import com.flex.support.fixedClock
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class ExportServiceTest {

    private lateinit var exportService: ExportService
    private val contentResolver: ContentResolver = mock()
    private val uri: Uri = mock()

    @BeforeEach
    fun setUp() {
        exportService = ExportService(fixedClock())
    }

    @Test
    fun `exportToCsv outputs Dienstgang oder Dienstreise as label for BUSINESS_TRIP day`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 4, 1),
            dayType = DayType.BUSINESS_TRIP,
            location = WorkLocation.OFFICE,
            startTime = LocalTime.of(7, 0),
            endTime = LocalTime.of(19, 0),
            grossMinutes = 720,
            breakMinutes = 0,
            netMinutes = 720,
            targetMinutes = 426,
            note = "Dienstreise München"
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 4),
            rows = listOf(row),
            totalNetMinutes = 720,
            totalTargetMinutes = 426,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        assertThat(csv).contains("01.04.2026;Mittwoch;Dienstgang / Dienstreise;Büro;07:00;19:00;12:00;0:00;12:00;7:06;+4:54;Dienstreise München")
    }

    @Test
    fun `exportToCsv correctly formats business trip with manual pause`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 4, 2),
            dayType = DayType.BUSINESS_TRIP,
            location = WorkLocation.OFFICE,
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(18, 0),
            grossMinutes = 600,
            breakMinutes = 60,
            netMinutes = 540,
            targetMinutes = 426,
            note = null
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 4),
            rows = listOf(row),
            totalNetMinutes = 540,
            totalTargetMinutes = 426,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        assertThat(csv).contains("02.04.2026;Donnerstag;Dienstgang / Dienstreise;Büro;08:00;18:00;10:00;1:00;9:00;7:06;+1:54;")
    }

    @Test
    fun `exportToCsv summary row calculates diff correctly including business trip`() {
        val tripRow = ExportDayRow(
            date = LocalDate.of(2026, 4, 1),
            dayType = DayType.BUSINESS_TRIP,
            location = WorkLocation.OFFICE,
            startTime = LocalTime.of(7, 0),
            endTime = LocalTime.of(19, 0),
            grossMinutes = 720,
            breakMinutes = 0,
            netMinutes = 720,
            targetMinutes = 426,
            note = null
        )
        val workRow = ExportDayRow(
            date = LocalDate.of(2026, 4, 2),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(16, 30),
            grossMinutes = 510,
            breakMinutes = 30,
            netMinutes = 480,
            targetMinutes = 426,
            note = null
        )
        val totalNet = 720L + 480L // 1200
        val totalTarget = 426L + 426L // 852
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 4),
            rows = listOf(tripRow, workRow),
            totalNetMinutes = totalNet,
            totalTargetMinutes = totalTarget,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        // Total net: 1200 min = 20:00, target: 852 min = 14:12, diff: +348 min = +5:48
        assertThat(csv).contains(";;;;;;;Gesamt;20:00;14:12;+5:48;")
    }

    @Test
    fun `exportToCsv correctly prints block rows and day summary row when hasMultipleLocations is true`() {
        val blocks = listOf(
            ExportBlockRow(
                startTime = LocalTime.of(8, 30),
                endTime = LocalTime.of(12, 0),
                location = WorkLocation.HOME_OFFICE,
                durationMinutes = 210
            ),
            ExportBlockRow(
                startTime = LocalTime.of(13, 0),
                endTime = LocalTime.of(17, 0),
                location = WorkLocation.OFFICE,
                durationMinutes = 240
            )
        )
        val row = ExportDayRow(
            date = LocalDate.of(2026, 7, 15),
            dayType = DayType.WORK,
            location = null,
            startTime = LocalTime.of(8, 30),
            endTime = LocalTime.of(17, 0),
            grossMinutes = 450,
            breakMinutes = 60,
            netMinutes = 390,
            targetMinutes = 426,
            note = "Split tag",
            hasMultipleLocations = true,
            blocks = blocks
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 7),
            rows = listOf(row),
            totalNetMinutes = 390,
            totalTargetMinutes = 426,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        assertThat(csv).contains("15.07.2026;Mittwoch;Arbeit;HO;08:30;12:00;3:30;-;3:30;-;-;\n")
        assertThat(csv).contains("15.07.2026;Mittwoch;Arbeit;Büro;13:00;17:00;4:00;-;4:00;-;-;\n")
        assertThat(csv).contains("15.07.2026;Mittwoch;Gesamt;-;08:30;17:00;7:30;1:00;6:30;7:06;-0:36;Split tag\n")
    }

    @Test
    fun `exportToCsv prints single row when hasMultipleLocations is false even with multiple blocks at same location`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 9, 3),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            startTime = LocalTime.of(8, 51),
            endTime = LocalTime.of(16, 38),
            grossMinutes = 340,
            breakMinutes = 130,
            netMinutes = 340,
            targetMinutes = 426,
            note = null,
            hasMultipleLocations = false,
            blocks = emptyList()
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = listOf(row),
            totalNetMinutes = 340,
            totalTargetMinutes = 426,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        val linesForDate = csv.lines().filter { it.startsWith("03.09.2026;") }
        assertThat(linesForDate).hasSize(1)
        assertThat(linesForDate.first()).isEqualTo("03.09.2026;Donnerstag;Arbeit;HO;08:51;16:38;5:40;2:10;5:40;7:06;-1:26;")
    }

    @Test
    fun `exportToCsv summary row includes minus sign when total diff is negative`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 9, 3),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            startTime = LocalTime.of(8, 51),
            endTime = LocalTime.of(16, 38),
            grossMinutes = 340,
            breakMinutes = 130,
            netMinutes = 340,
            targetMinutes = 426,
            note = null
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = listOf(row),
            totalNetMinutes = 340,
            totalTargetMinutes = 426,
            settings = Settings()
        )

        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        assertThat(csv).contains(";;;;;;;Gesamt;5:40;7:06;-1:26;")
    }

    @Test
    fun `exportToCsv throws IOException when openOutputStream returns null`() {
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = emptyList(),
            totalNetMinutes = 0,
            totalTargetMinutes = 0,
            settings = Settings()
        )
        whenever(contentResolver.openOutputStream(uri)).thenReturn(null)

        org.junit.jupiter.api.assertThrows<java.io.IOException> {
            exportService.exportToCsv(data, uri, contentResolver)
        }
    }

    @Test
    fun `exportToCsv summary row aligns with 12 header columns`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 9, 1),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(16, 30),
            grossMinutes = 510,
            breakMinutes = 30,
            netMinutes = 480,
            targetMinutes = 426,
            note = null
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = listOf(row),
            totalNetMinutes = 480,
            totalTargetMinutes = 426,
            settings = Settings()
        )
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val lines = outputStream.toString(Charsets.UTF_8.name())
            .removePrefix("\uFEFF")
            .trimEnd('\n')
            .lines()
        val headerCols = lines.first().split(";")
        val summaryCols = lines.last().split(";")

        assertThat(headerCols).hasSize(12)
        assertThat(summaryCols).hasSize(12)
        assertThat(summaryCols[7]).isEqualTo("Gesamt")
        assertThat(summaryCols[8]).isEqualTo("8:00")
        assertThat(summaryCols[9]).isEqualTo("7:06")
        assertThat(summaryCols[10]).isEqualTo("+0:54")
        assertThat(summaryCols[11]).isEmpty()
    }

    @Test
    fun `exportToCsv quotes notes with semicolons and double quotes per RFC 4180 on single and split rows`() {
        val singleRow = ExportDayRow(
            date = LocalDate.of(2026, 9, 1),
            dayType = DayType.WORK,
            location = WorkLocation.OFFICE,
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(16, 30),
            grossMinutes = 510,
            breakMinutes = 30,
            netMinutes = 480,
            targetMinutes = 426,
            note = "Büro; \"Projekt A\""
        )
        val splitRow = ExportDayRow(
            date = LocalDate.of(2026, 9, 2),
            dayType = DayType.WORK,
            location = null,
            startTime = LocalTime.of(8, 30),
            endTime = LocalTime.of(17, 0),
            grossMinutes = 450,
            breakMinutes = 60,
            netMinutes = 390,
            targetMinutes = 426,
            note = "Split; \"Q3\" Review",
            hasMultipleLocations = true,
            blocks = listOf(
                ExportBlockRow(
                    startTime = LocalTime.of(8, 30),
                    endTime = LocalTime.of(12, 0),
                    location = WorkLocation.HOME_OFFICE,
                    durationMinutes = 210
                ),
                ExportBlockRow(
                    startTime = LocalTime.of(13, 0),
                    endTime = LocalTime.of(17, 0),
                    location = WorkLocation.OFFICE,
                    durationMinutes = 240
                )
            )
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = listOf(singleRow, splitRow),
            totalNetMinutes = 870,
            totalTargetMinutes = 852,
            settings = Settings()
        )
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val csv = outputStream.toString(Charsets.UTF_8.name())
        assertThat(csv).contains(
            """01.09.2026;Dienstag;Arbeit;Büro;08:00;16:30;8:30;0:30;8:00;7:06;+0:54;"Büro; ""Projekt A""${'"'}"""
        )
        assertThat(csv).contains(
            """02.09.2026;Mittwoch;Gesamt;-;08:30;17:00;7:30;1:00;6:30;7:06;-0:36;"Split; ""Q3"" Review${'"'}"""
        )
        assertThat(csv).doesNotContain("Büro, ")
    }

    @Test
    fun `exportToCsv normalizes CR and LF in note without breaking row structure`() {
        val row = ExportDayRow(
            date = LocalDate.of(2026, 9, 3),
            dayType = DayType.WORK,
            location = WorkLocation.HOME_OFFICE,
            startTime = LocalTime.of(8, 0),
            endTime = LocalTime.of(16, 30),
            grossMinutes = 510,
            breakMinutes = 30,
            netMinutes = 480,
            targetMinutes = 426,
            note = "Zeile 1\r\nZeile 2\nZeile 3\rEnde"
        )
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = listOf(row),
            totalNetMinutes = 480,
            totalTargetMinutes = 426,
            settings = Settings()
        )
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val lines = outputStream.toString(Charsets.UTF_8.name())
            .removePrefix("\uFEFF")
            .trimEnd('\n')
            .lines()
        assertThat(lines).hasSize(3)
        assertThat(lines[1]).endsWith(";Zeile 1 Zeile 2 Zeile 3 Ende")
    }

    @Test
    fun `exportToCsv neutralizes formula injection prefixes in note including leading whitespace`() {
        val notes = listOf(
            "=CMD()",
            "+1+1",
            "-1+1",
            "@SUM(A1)",
            "\t=1+1",
            "\r=1+1",
            "  =CMD()",
            "\n=1+1",
            "\u00A0+1",
            "\t+1;foo",
            "Sprint - Review",
            "  Normale Notiz"
        )
        val rows = notes.mapIndexed { index, note ->
            ExportDayRow(
                date = LocalDate.of(2026, 9, index + 1),
                dayType = DayType.WORK,
                location = WorkLocation.OFFICE,
                startTime = LocalTime.of(8, 0),
                endTime = LocalTime.of(16, 30),
                grossMinutes = 510,
                breakMinutes = 30,
                netMinutes = 480,
                targetMinutes = 426,
                note = note
            )
        }
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = rows,
            totalNetMinutes = 480L * notes.size,
            totalTargetMinutes = 426L * notes.size,
            settings = Settings()
        )
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val lines = outputStream.toString(Charsets.UTF_8.name())
            .removePrefix("\uFEFF")
            .trimEnd('\n')
            .lines()
        assertThat(lines).hasSize(notes.size + 2)
        assertThat(lines[1]).endsWith(";+0:54;'=CMD()")
        assertThat(lines[2]).endsWith(";+0:54;'+1+1")
        assertThat(lines[3]).endsWith(";+0:54;'-1+1")
        assertThat(lines[4]).endsWith(";+0:54;'@SUM(A1)")
        assertThat(lines[5]).endsWith(";+0:54;'\t=1+1")
        assertThat(lines[6]).endsWith(";+0:54;' =1+1")
        assertThat(lines[7]).endsWith(";+0:54;'  =CMD()")
        assertThat(lines[8]).endsWith(";+0:54;' =1+1")
        assertThat(lines[9]).endsWith(";+0:54;'\u00A0+1")
        assertThat(lines[10]).endsWith(""";+0:54;"'${'\t'}+1;foo${'"'}""")
        assertThat(lines[11]).endsWith(";+0:54;Sprint - Review")
        assertThat(lines[12]).endsWith(";+0:54;  Normale Notiz")
    }

    @Test
    fun `exportToCsv keeps signed duration cells and placeholders intact while neutralizing formula note`() {
        val rows = listOf(
            ExportDayRow(
                LocalDate.of(2026, 9, 1), DayType.WORK, WorkLocation.OFFICE,
                LocalTime.of(8, 0), LocalTime.of(16, 36), 516, 30, 486, 426, "+Note"
            ),
            ExportDayRow(
                LocalDate.of(2026, 9, 2), DayType.WORK, WorkLocation.HOME_OFFICE,
                LocalTime.of(8, 0), LocalTime.of(15, 36), 456, 30, 426, 426, null
            ),
            ExportDayRow(
                LocalDate.of(2026, 9, 3), DayType.WORK, WorkLocation.HOME_OFFICE,
                LocalTime.of(8, 0), LocalTime.of(15, 6), 426, 30, 396, 426, null
            ),
            ExportDayRow(LocalDate.of(2026, 9, 5), null, null, null, null, 0, 0, 0, 0, null)
        )
        val data = ExportData(YearMonth.of(2026, 9), rows, 1308, 1278, Settings())
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val lines = outputStream.toString(Charsets.UTF_8.name()).removePrefix("\uFEFF").trimEnd('\n').lines()
        assertThat(lines[1].split(";")[10]).isEqualTo("+1:00")
        assertThat(lines[1].split(";")[11]).isEqualTo("'+Note")
        assertThat(lines[2].split(";")[10]).isEqualTo("+0:00")
        assertThat(lines[3].split(";")[10]).isEqualTo("-0:30")
        assertThat(lines[4]).isEqualTo("05.09.2026;Samstag;-;-;-;-;-;-;-;-;-;")
    }

    @Test
    fun `exportToCsv neutralizes invisible format control prefixes and normalizes Unicode line separators`() {
        val expectations = listOf(
            "\uFEFF=1" to "'\uFEFF=1",
            "\u200B=1" to "'\u200B=1",
            "\u200C+1" to "'\u200C+1",
            "\u200D-1" to "'\u200D-1",
            "\u2060@SUM(1)" to "'\u2060@SUM(1)",
            "\u180E=1" to "'\u180E=1",
            "\u0085=1" to "' =1",
            "\u0000=1" to "'\u0000=1",
            "\u0001=1" to "'\u0001=1",
            "\u001B=1" to "'\u001B=1",
            "line1\u0085line2" to "line1 line2",
            "line1\u2028=CMD()" to "line1 =CMD()",
            "line1\u2029+1" to "line1 +1"
        )
        val rows = expectations.mapIndexed { index, (note, _) ->
            ExportDayRow(
                LocalDate.of(2026, 9, index + 1), DayType.WORK, WorkLocation.OFFICE,
                LocalTime.of(8, 0), LocalTime.of(16, 30), 510, 30, 480, 426, note
            )
        }
        val data = ExportData(
            yearMonth = YearMonth.of(2026, 9),
            rows = rows,
            totalNetMinutes = 480L * expectations.size,
            totalTargetMinutes = 426L * expectations.size,
            settings = Settings()
        )
        val outputStream = ByteArrayOutputStream()
        whenever(contentResolver.openOutputStream(uri)).thenReturn(outputStream)

        exportService.exportToCsv(data, uri, contentResolver)

        val rawCsv = outputStream.toString(Charsets.UTF_8.name()).removePrefix("\uFEFF")
        assertThat(rawCsv).doesNotContain("\u0085")
        assertThat(rawCsv).doesNotContain("\u2028")
        assertThat(rawCsv).doesNotContain("\u2029")
        val lines = rawCsv.trimEnd('\n').lines()
        assertThat(lines).hasSize(expectations.size + 2)
        expectations.forEachIndexed { index, (_, expectedNote) ->
            assertThat(lines[index + 1]).endsWith(";+0:54;$expectedNote")
        }
    }

    @Test
    fun `ExportService exposes only explicit Clock constructor without no-arg default`() {
        val constructors = ExportService::class.java.constructors.map { it.parameterTypes.toList() }
        assertThat(constructors).containsExactly(listOf(java.time.Clock::class.java))
    }
}
