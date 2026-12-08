package com.buhat.tracker.domain

/** One CSV record. [line] is the 1-based physical line where the record starts. */
data class CsvRow(val line: Int, val fields: List<String>)

class CsvException(message: String) : Exception(message)

private const val MAX_CSV_ROWS = 100_000

// RFC 4180-style reader. Strong exports use ';' and quote every text field.
fun parseCsv(text: String, delimiter: Char = ';'): List<CsvRow> {
    val src = text.removePrefix("\uFEFF")
    val rows = mutableListOf<CsvRow>()
    var i = 0
    var line = 1
    var expectedFields: Int? = null

    while (i < src.length) {
        val c = src[i]
        if (c == '\r' || c == '\n') {
            i += if (c == '\r' && i + 1 < src.length && src[i + 1] == '\n') 2 else 1
            line++
            continue
        }

        val startLine = line
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var fieldStart = true
        var inQuotes = false

        while (true) {
            if (i >= src.length) {
                if (inQuotes) throw CsvException("Row $startLine: The quoted field is never closed.")
                fields.add(field.toString())
                break
            }
            val ch = src[i]
            if (inQuotes) {
                when {
                    ch == '"' && i + 1 < src.length && src[i + 1] == '"' -> {
                        field.append('"')
                        i += 2
                        val expected = expectedFields
                        if (expected != null && closesRecord(src, i, delimiter, expected - fields.size - 1)) {
                            inQuotes = false
                        }
                    }
                    ch == '"' -> {
                        i++
                        val next = if (i < src.length) src[i] else null
                        if (next != null && next != delimiter && next != '\r' && next != '\n') {
                            field.append('"')
                        } else {
                            inQuotes = false
                        }
                    }
                    ch == '\r' || ch == '\n' -> {
                        field.append('\n')
                        i += if (ch == '\r' && i + 1 < src.length && src[i + 1] == '\n') 2 else 1
                        line++
                    }
                    else -> {
                        field.append(ch)
                        i++
                    }
                }
            } else {
                when (ch) {
                    delimiter -> {
                        fields.add(field.toString())
                        field.clear()
                        i++
                        fieldStart = true
                    }
                    '"' -> {
                        if (!fieldStart) {
                            throw CsvException("Row $startLine: Unexpected quote inside an unquoted field.")
                        }
                        inQuotes = true
                        fieldStart = false
                        i++
                    }
                    '\r', '\n' -> {
                        fields.add(field.toString())
                        i += if (ch == '\r' && i + 1 < src.length && src[i + 1] == '\n') 2 else 1
                        line++
                        break
                    }
                    else -> {
                        field.append(ch)
                        fieldStart = false
                        i++
                    }
                }
            }
        }
        rows.add(CsvRow(startLine, fields))
        if (expectedFields == null) expectedFields = fields.size
        if (rows.size > MAX_CSV_ROWS) {
            throw CsvException("The file has more than $MAX_CSV_ROWS rows.")
        }
    }
    return rows
}

// Strong wraps every field in quotes but does not escape a quote that ends a note,
// so a real export can contain `"used 5"";"`. Treat that pair as a quote plus the
// closing quote only when doing so completes the record with the header's field
// count; otherwise keep the RFC reading.
private fun closesRecord(src: String, after: Int, delimiter: Char, remaining: Int): Boolean {
    if (remaining < 0) return false
    if (after < src.length && src[after] != delimiter && src[after] != '\r' && src[after] != '\n') {
        return false
    }
    return trailingFields(src, after, delimiter, remaining) == remaining
}

// Number of fields left on this physical line when the current field ends at [from],
// or -1 when the line does not end outside quotes.
private fun trailingFields(src: String, from: Int, delimiter: Char, remaining: Int): Int {
    if (from >= src.length) return 0
    if (src[from] == '\r' || src[from] == '\n') return 0

    var i = from + 1
    var fields = 0
    var inQuotes = false
    var fieldStart = true
    while (i < src.length) {
        val ch = src[i]
        if (inQuotes) {
            when {
                ch == '"' && i + 1 < src.length && src[i + 1] == '"' -> {
                    val after = i + 2
                    val boundary = after >= src.length ||
                        src[after] == delimiter || src[after] == '\r' || src[after] == '\n'
                    i = after
                    if (boundary) inQuotes = false
                }
                ch == '"' -> {
                    inQuotes = false
                    i++
                }
                ch == '\r' || ch == '\n' -> return -1
                else -> i++
            }
        } else {
            when (ch) {
                delimiter -> {
                    fields++
                    if (fields > remaining) return -1
                    fieldStart = true
                    i++
                }
                '\r', '\n' -> return fields + 1
                '"' -> {
                    if (!fieldStart) return -1
                    inQuotes = true
                    fieldStart = false
                    i++
                }
                else -> {
                    fieldStart = false
                    i++
                }
            }
        }
    }
    return if (inQuotes) -1 else fields + 1
}
