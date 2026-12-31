package com.auth.thekami.fileio

import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.provisioningIdentity

enum class ImportStatus(val label: String) {
    READY("Ready to import"), DUPLICATE("Duplicate"), INVALID("Invalid"), UNSUPPORTED("Unsupported"), IMPORTED("Imported"), FAILED("Not saved")
}

data class ReviewedImportRow(val row: ImportRow, val status: ImportStatus, val detail: String? = null)

data class ImportReview(val format: String, val rows: List<ReviewedImportRow>, val completed: Boolean = false) {
    val pendingAccounts get() = rows.filter { it.status == ImportStatus.READY }.map { checkNotNull(it.row.account) }

    fun finish(outcomes: List<Boolean>): ImportReview {
        require(outcomes.size == rows.count { it.status == ImportStatus.READY })
        val iterator = outcomes.iterator()
        return copy(completed = true, rows = rows.map {
            if (it.status != ImportStatus.READY) it else if (iterator.next()) it.copy(status = ImportStatus.IMPORTED)
            else it.copy(status = ImportStatus.DUPLICATE, detail = "Already in your vault")
        })
    }

    fun failed(reason: String): ImportReview = copy(completed = true, rows = rows.map {
        if (it.status == ImportStatus.READY) it.copy(status = ImportStatus.FAILED, detail = reason) else it
    })

    companion object {
        fun prepare(decoded: DecodedAccounts, existing: List<OtpAuthUri>): ImportReview {
            val saved = existing.associateBy { it.provisioningIdentity() }
            val seen = mutableMapOf<OtpAuthUri, OtpAuthUri>()
            return ImportReview(decoded.format, decoded.rows.map { row ->
                val account = row.account ?: return@map ReviewedImportRow(row,
                    if (row.unsupported) ImportStatus.UNSUPPORTED else ImportStatus.INVALID, row.problem)
                val identity = account.provisioningIdentity()
                val prior = saved[identity] ?: seen.putIfAbsent(identity, account)
                when {
                    prior != null && account.type == OtpType.HOTP && prior.counter != account.counter -> {
                        val source = if (identity in saved) "Vault" else "First entry"
                        ReviewedImportRow(row, ImportStatus.DUPLICATE,
                            "HOTP counter mismatch. $source: ${prior.counter}; incoming: ${account.counter}. Skipped. Check the counter before switching devices.")
                    }
                    identity in saved -> ReviewedImportRow(row, ImportStatus.DUPLICATE, "Already in your vault")
                    prior != null -> ReviewedImportRow(row, ImportStatus.DUPLICATE, "Repeated in this export")
                    else -> ReviewedImportRow(row, ImportStatus.READY, row.warning)
                }
            })
        }
    }
}
