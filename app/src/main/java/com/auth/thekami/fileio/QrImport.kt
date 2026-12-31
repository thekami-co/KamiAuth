package com.auth.thekami.fileio

import com.auth.thekami.migration.GoogleAuthMigrationParser
import com.auth.thekami.migration.KamiQrTransfer

/** One transfer at a time. Never combine unrelated exports or commit a partial review. */
internal class QrImport(private val codec: AccountFileCodec) {
    private var kami = KamiQrTransfer.Collector()
    private val google = mutableMapOf<Int, GoogleAuthMigrationParser.Batch>()
    var progress: String? = null
        private set

    fun clear() {
        kami.clear()
        google.clear()
        progress = null
    }

    fun accept(codes: List<String>): DecodedAccounts? {
        if (codes.isEmpty() || codes.size > 256) throw ImportFailure("Choose an image with 1–256 QR codes.")
        val distinct = codes.distinct()
        if (distinct.all(GoogleAuthMigrationParser::canParse) && !kami.inProgress) return acceptGoogle(distinct)
        if (distinct.all { it.startsWith(KamiQrTransfer.Prefix) } && google.isEmpty()) {
            return acceptKami(distinct)
        }
        if (kami.inProgress || google.isNotEmpty()) throw ImportFailure("Finish this QR transfer or reset it first.")
        if (distinct.any { it.startsWith(KamiQrTransfer.Prefix) || GoogleAuthMigrationParser.canParse(it) }) {
            throw ImportFailure("Choose one transfer format at a time.")
        }
        if (distinct.none { it.startsWith("otpauth://", true) }) throw ImportFailure("No supported setup QR found.")
        return DecodedAccounts("OTP QR", distinct.mapIndexed { index, raw -> codec.qrRow("QR ${index + 1}", raw) })
    }

    private fun acceptKami(codes: List<String>): DecodedAccounts? {
        // Stage the whole image. A rejected image must not add or consume any prior frames.
        val staged = if (codes.size == 1) kami else kami.snapshot()
        try {
            var last: KamiQrTransfer.Progress? = null
            for (raw in codes.sortedByDescending(staged::alreadyReceived)) {
                if (last?.message != null) throw ImportFailure("Choose one QR transfer at a time.")
                last = try { staged.accept(raw) } catch (_: Exception) {
                    if (!kami.inProgress) throw ImportFailure("Invalid or damaged transfer. Scan every frame again.")
                    throw ImportFailure("This image does not match. Your previous frames are still saved.")
                }
            }
            val frame = checkNotNull(last)
            val message = frame.message
            if (message == null) {
                if (kami !== staged) { kami.clear(); kami = staged }
                progress = "Received ${frame.received} of ${frame.total} frames"
                return null
            }
            val result = codec.decode(message.text)
            if (result.entries.size != message.accounts || result.skipped != 0) throw ImportFailure("QR account count doesn't match")
            clear()
            return result
        } finally {
            if (staged !== kami) staged.clear()
            if (!kami.inProgress) progress = null
        }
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
            when {
                entry.unsupported != null -> ImportRow(source, null, null, entry.unsupported, unsupported = true)
                entry.account == null -> ImportRow(source, null, null, "Invalid Google OTP fields")
                entry.ambiguousLabel -> codec.prepared(source, entry.account).copy(
                    warning = "The label prefix differs from the service. Confirm the account before importing.",
                    requiresReview = true)
                else -> codec.prepared(source, entry.account)
            }
        })
    }
}
