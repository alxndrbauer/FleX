package com.flex.data.export

internal object CsvCellFormatter {
    private val FORMULA_PREFIX_CHARS = charArrayOf('=', '+', '-', '@', '\t', '\r', '\n')
    private val TRIMMED_FORMULA_CHARS = charArrayOf('=', '+', '-', '@')
    private val CSV_QUOTE_TRIGGERS = charArrayOf(';', '"', '\r', '\n')

    fun escapeCell(value: String): String {
        return if (value.indexOfAny(CSV_QUOTE_TRIGGERS) >= 0) {
            val escaped = value.replace("\"", "\"\"")
            "\"$escaped\""
        } else {
            value
        }
    }

    fun joinRow(vararg cells: String): String =
        cells.joinToString(separator = ";", transform = ::escapeCell)

    fun appendRow(sb: StringBuilder, vararg cells: String) {
        sb.append(joinRow(*cells)).append('\n')
    }

    fun sanitizeNote(note: String?): String {
        if (note.isNullOrEmpty()) return ""
        val singleLine = note
            .replace("\r\n", " ")
            .replace('\r', ' ')
            .replace('\n', ' ')
            .replace('\u0085', ' ')
            .replace('\u2028', ' ')
            .replace('\u2029', ' ')
        val trimmed = singleLine.trimStart {
            it.isWhitespace() ||
                Character.isISOControl(it) ||
                it.category == CharCategory.FORMAT ||
                it == '\u180E' ||
                it == '\u00A0'
        }
        val isFormula = singleLine.firstOrNull()?.let { it in FORMULA_PREFIX_CHARS } == true ||
            trimmed.firstOrNull()?.let { it in TRIMMED_FORMULA_CHARS } == true
        return if (isFormula) "'$singleLine" else singleLine
    }
}
