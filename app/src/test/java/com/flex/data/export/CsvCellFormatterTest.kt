package com.flex.data.export

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

class CsvCellFormatterTest {

    @Test
    fun `sanitizeNote neutralizes invisible format and control prefixes before formula triggers`() {
        val prefixes = listOf(
            "\uFEFF",
            "\u200B",
            "\u200C",
            "\u200D",
            "\u2060",
            "\u180E",
            "\u0000",
            "\u0001",
            "\u001B"
        )
        val triggers = listOf("=1", "+1", "-1", "@SUM(1)")

        for (prefix in prefixes) {
            for (trigger in triggers) {
                val input = "$prefix$trigger"
                assertThat(CsvCellFormatter.sanitizeNote(input)).isEqualTo("'$input")
            }
        }

        // \u0085 is both an ISO control char and a Unicode line separator normalized to space
        for (trigger in triggers) {
            assertThat(CsvCellFormatter.sanitizeNote("\u0085$trigger")).isEqualTo("' $trigger")
        }

        assertThat(CsvCellFormatter.sanitizeNote("\uFEFF \u200B\t=CMD()")).isEqualTo("'\uFEFF \u200B\t=CMD()")
    }

    @Test
    fun `sanitizeNote normalizes CR LF and Unicode line separators to space`() {
        assertThat(CsvCellFormatter.sanitizeNote("line1\u0085line2")).isEqualTo("line1 line2")
        assertThat(CsvCellFormatter.sanitizeNote("line1\u2028line2")).isEqualTo("line1 line2")
        assertThat(CsvCellFormatter.sanitizeNote("line1\u2029line2")).isEqualTo("line1 line2")
        assertThat(CsvCellFormatter.sanitizeNote("line1\u2028=CMD()")).isEqualTo("line1 =CMD()")
        assertThat(CsvCellFormatter.sanitizeNote("line1\u2029+1")).isEqualTo("line1 +1")
        assertThat(CsvCellFormatter.sanitizeNote("a\r\nb\rc\nd\u0085e\u2028f\u2029g"))
            .isEqualTo("a b c d e f g")
        assertThat(CsvCellFormatter.sanitizeNote("\u2028=CMD()")).isEqualTo("' =CMD()")
        assertThat(CsvCellFormatter.sanitizeNote("\u2029+1")).isEqualTo("' +1")
    }

    @Test
    fun `sanitizeNote leaves safe inputs untouched`() {
        assertThat(CsvCellFormatter.sanitizeNote("Sprint - Review")).isEqualTo("Sprint - Review")
        assertThat(CsvCellFormatter.sanitizeNote("  Normale Notiz")).isEqualTo("  Normale Notiz")
        assertThat(CsvCellFormatter.sanitizeNote("C++ Notes")).isEqualTo("C++ Notes")
        assertThat(CsvCellFormatter.sanitizeNote("")).isEmpty()
        assertThat(CsvCellFormatter.sanitizeNote(null)).isEmpty()
        assertThat(CsvCellFormatter.sanitizeNote("\"=1+1")).isEqualTo("\"=1+1")
    }

    @Test
    fun `escapeCell and joinRow follow RFC 4180 quoting rules`() {
        assertThat(CsvCellFormatter.escapeCell("plain")).isEqualTo("plain")
        assertThat(CsvCellFormatter.escapeCell("a;b")).isEqualTo("\"a;b\"")
        assertThat(CsvCellFormatter.escapeCell("a\"b")).isEqualTo(""" "a""b" """.trim())
        assertThat(CsvCellFormatter.escapeCell("a\nb")).isEqualTo(
            """
            "a
            b"
            """.trimIndent()
        )
        assertThat(CsvCellFormatter.joinRow("A", "B;C", "\"D\"")).isEqualTo("""A;"B;C";""${'"'}D""${'"'}""")

        val sb = StringBuilder()
        CsvCellFormatter.appendRow(sb, "col1", "col2;x")
        assertThat(sb.toString()).isEqualTo("""col1;"col2;x"${'\n'}""")
    }
}
