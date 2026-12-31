package com.auth.thekami.fileio

/** Content detection uses the published Bitwarden password-manager headers, not a .csv suffix. */
internal object BitwardenCsv {
    data class Entry(val row: Int, val name: String?, val username: String?, val otp: String, val problem: String? = null)

    fun decode(text: String): List<Entry>? {
        val firstLine = text.lineSequence().firstOrNull().orEmpty()
        if (!firstLine.contains("login_totp") || !firstLine.contains("login_username")) return null
        val rows = records(text).iterator()
        if (!rows.hasNext()) return null
        val header = rows.next().second
        val otp = header.indexOf("login_totp")
        val username = header.indexOf("login_username")
        val name = header.indexOf("name")
        if (otp < 0 || username < 0 || name < 0) return null
        if (header.distinct().size != header.size) throw ImportFailure("Duplicate CSV headings")
        val result = mutableListOf<Entry>()
        while (rows.hasNext()) {
            val (line, values) = rows.next()
            if (values.all(String::isBlank)) continue
            if (values.size == header.size && values[otp].isBlank()) continue
            if (result.size >= MaxImportEntries) throw ImportFailure("Too many accounts in one import")
            result.add(Entry(line, values.getOrNull(name), values.getOrNull(username), values.getOrNull(otp).orEmpty(),
                "Column count does not match the CSV header".takeIf { values.size != header.size }))
        }
        return result
    }

    private fun records(text: String): Sequence<Pair<Int, List<String>>> = sequence {
        var index = 0
        var line = 1
        var start = 1
        var quoted = false
        var closed = false
        val field = StringBuilder()
        val fields = mutableListOf<String>()
        while (index < text.length) {
            val char = text[index++]
            when {
                quoted && char == '"' -> if (text.getOrNull(index) == '"') { field.append('"'); index++ }
                    else { quoted = false; closed = true }
                quoted -> { field.append(char); if (char == '\n') line++ }
                char == '"' && field.isEmpty() && !closed -> quoted = true
                char == ',' -> { fields.add(field.toString()); field.clear(); closed = false }
                char == '\r' || char == '\n' -> {
                    if (char == '\r' && text.getOrNull(index) == '\n') index++
                    fields.add(field.toString())
                    yield(start to fields.toList())
                    field.clear(); fields.clear(); closed = false; start = ++line
                }
                closed || char == '"' -> throw ImportFailure("Malformed CSV quoting at line $line")
                else -> field.append(char)
            }
        }
        if (quoted) throw ImportFailure("Unclosed CSV field at line $start")
        if (fields.isNotEmpty() || field.isNotEmpty() || closed) yield(start to (fields + field.toString()))
    }
}
