package com.ritikqrscanner.app.data

import java.io.Reader

internal object LocalCsv {
    fun read(reader: Reader, maxRows: Int = 501): List<List<String>> {
        val input = reader.buffered()
        var value = input.read()
        if (value == 0xfeff) value = input.read()
        val rows = mutableListOf<List<String>>()
        val fields = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var closed = false
        var count = 0
        fun finishField() {
            fields.add(field.toString())
            require(fields.size <= 16) { "Too many CSV columns." }
            field.clear()
            closed = false
        }
        fun finishRow() {
            finishField()
            if (fields.any(String::isNotBlank)) rows.add(fields.toList())
            require(rows.size <= maxRows) { "Import up to ${maxRows - 1} labels at a time." }
            fields.clear()
        }
        while (value != -1) {
            require(++count <= 1_000_000) { "CSV is too large." }
            val character = value.toChar()
            value = input.read()
            if (quoted) {
                if (character == '"' && value == '"'.code) {
                    field.append('"')
                    value = input.read()
                } else if (character == '"') { quoted = false; closed = true }
                else field.append(character)
            } else when (character) {
                ',' -> finishField()
                '\n', '\r' -> {
                    if (character == '\r' && value == '\n'.code) value = input.read()
                    finishRow()
                }
                '"' -> {
                    require(field.isEmpty() && !closed) { "Invalid CSV quoting." }
                    quoted = true
                }
                else -> {
                    require(!closed) { "Invalid CSV quoting." }
                    field.append(character)
                }
            }
        }
        require(!quoted) { "Unclosed CSV quote." }
        if (fields.isNotEmpty() || field.isNotEmpty() || closed) finishRow()
        return rows
    }

    fun cell(value: String): String {
        // Keep formula-like QR content inert when a CSV is opened in a spreadsheet.
        val text = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') ||
            value.firstOrNull() in listOf('\t', '\r', '\n')) "'$value" else value
        return "\"" + text.replace("\"", "\"\"") + "\""
    }
}
