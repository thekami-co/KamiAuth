package com.auth.thekami.fileio

import com.auth.thekami.migration.GoogleAuthMigrationParser
import com.auth.thekami.migration.KamiQrTransfer

/** One transfer at a time. Never combine unrelated exports or commit a partial review. */
internal class QrImport(private val codec: AccountFileCodec) {
    private val kami = KamiQrTransfer.Collector()
    private val google = mutableMapOf<Int, GoogleAuthMigrationParser.Batch>()
    private var kamiActive = false
    var progress: String? = null
        private set

    fun clear() {
        kami.clear()
        kamiActive = false
        google.clear()
        progress = null
    }

    fun accept(codes: List<String>): DecodedAccounts? {
        if (codes.isEmpty() || codes.size > 256) throw ImportFailure("Choose an image with 1–256 QR codes.")
        val distinct = codes.distinct()
        if (distinct.all(GoogleAuthMigrationParser::canParse) && !kamiActive) return acceptGoogle(distinct)
        if (distinct.all { it.startsWith(KamiQrTransfer.Prefix) } && google.isEmpty()) {
            var result: DecodedAccounts? = null
            // Check repeats before the final missing frame clears the collector.
            for (raw in distinct.sortedByDescending(kami::alreadyReceived)) {
                if (result != null) throw ImportFailure("Choose one QR transfer at a time.")
                val frame = try { kami.accept(raw) } catch (_: Exception) {
                    if (!kami.inProgress) {
                        clear()
                        throw ImportFailure("Invalid or damaged transfer. Scan every frame again.")
                    }
                    throw ImportFailure("Invalid or unrelated frame. Continue this transfer or reset the scanner.")
                }
                val complete = frame.message
                kamiActive = complete == null
                if (complete == null) progress = "Received ${frame.received} of ${frame.total} frames"
                else {
                    progress = null
                    result = codec.decode(complete.text)
                    if (result.entries.size != complete.accounts || result.skipped != 0) throw ImportFailure("QR account count doesn't match")
                }
            }
            return result
        }
        if (kamiActive || google.isNotEmpty()) throw ImportFailure("Finish this QR transfer or reset it first.")
        if (distinct.any { it.startsWith(KamiQrTransfer.Prefix) || GoogleAuthMigrationParser.canParse(it) }) {
            throw ImportFailure("Choose one transfer format at a time.")
        }
        if (distinct.none { it.startsWith("otpauth://", true) }) throw ImportFailure("No supported setup QR found.")
        return DecodedAccounts("OTP QR", distinct.mapIndexed { index, raw -> codec.qrRow("QR ${index + 1}", raw) })
    }

    private fun acceptGoogle(codes: List<String>): DecodedAccounts? {
        val parts = google.toMutableMap()
        var count = parts.values.sumOf { it.rows.size }
        for (raw in codes) {
            val part = try { GoogleAuthMigrationParser.parseBatch(raw) } catch (_: IllegalArgumentException) {
                throw ImportFailure("Invalid Google Authenticator transfer QR.")
            }
            val first = parts.values.firstOrNull()
            if (first != null && (first.id != part.id || first.total != part.total)) {
                throw ImportFailure("Different Google transfer. Finish this one or reset the scanner.")
            }
            val previous = parts[part.index]
            if (previous != null) {
                if (previous.rows != part.rows) throw ImportFailure("Conflicting Google QR part. Reset and scan again.")
                continue
            }
            count += part.rows.size
            if (count > MaxImportEntries) throw ImportFailure("Too many accounts in this transfer.")
            parts[part.index] = part
        }
        val total = parts.values.first().total
        if (parts.size < total) {
            google.putAll(parts)
            val next = (0 until total).first { it !in parts } + 1
            progress = "Google Authenticator: ${parts.size} of $total received. Scan part $next."
            return null
        }
        val entries = (0 until total).flatMap { parts.getValue(it).rows }
        clear()
        return DecodedAccounts("Google Authenticator QR", entries.mapIndexed { index, entry ->
            val source = "Entry ${index + 1}"
            if (entry == null) ImportRow(source, null, null, "Invalid or unsupported Google OTP fields")
            else codec.prepared(source, entry)
        })
    }
}
