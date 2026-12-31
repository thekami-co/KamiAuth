package com.auth.thekami.fileio

import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.otp.provisioningIdentity
import tech.thekami.kamiauth.storage.domain.model.OtpAccount

enum class ImportStatus(val label: String) {
    READY("Ready to import"), DUPLICATE("Duplicate"), INVALID("Invalid"), UNSUPPORTED("Unsupported"), IMPORTED("Imported"), FAILED("Not saved"), REVIEW("Needs review"), SKIPPED("Skipped")
}

data class ReviewedImportRow(val row: ImportRow, val status: ImportStatus, val detail: String? = null,
                             val choiceGroup: Int? = null, val mergeId: String? = null)

data class ImportReview(val format: String, val rows: List<ReviewedImportRow>, val completed: Boolean = false,
                        val part: BackupPart? = null) {
    val pendingAccounts get() = rows.filter { it.status == ImportStatus.READY }.map { checkNotNull(it.row.account) }

    fun choose(index: Int, include: Boolean): ImportReview {
        val selected = rows.getOrNull(index) ?: return this
        if (completed) return this
        if (selected.mergeId != null) return copy(rows = rows.toMutableList().apply {
            this[index] = selected.copy(status = if (include) ImportStatus.READY else ImportStatus.DUPLICATE)
        })
        val group = selected.choiceGroup ?: return this
        return copy(rows = rows.mapIndexed { i, item ->
            if (item.choiceGroup != group) item else item.copy(status =
                if (include && i == index) ImportStatus.READY else ImportStatus.SKIPPED)
        })
    }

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
        fun prepare(decoded: DecodedAccounts, existing: List<OtpAuthUri>, vault: List<OtpAccount> = emptyList()): ImportReview {
            val saved = existing.associateBy { it.provisioningIdentity() }
            val metadata = vault.associateBy { it.otpAuthUri.provisioningIdentity() }
            val keys = decoded.rows.map { it.account?.provisioningIdentity() }
            val groups = keys.indices.filter { keys[it] != null }.groupBy { keys[it]!! }
            // Compare probable aliases only. Never merge two accounts based on their seed.
            fun OtpAuthUri.alias(): OtpAuthUri {
                var name = accountName
                val prefix = issuer?.let { "$it:" }
                if (prefix != null) while (name.startsWith(prefix)) name = name.removePrefix(prefix).trimStart()
                return copy(accountName = name)
            }
            val aliases = (saved.keys + groups.keys).groupBy { it.alias() }
            val conflicts = groups.filter { (identity, indices) -> identity.type == OtpType.HOTP &&
                indices.map { decoded.rows[it].account?.counter }.distinct().size > 1 }.keys
            return ImportReview(decoded.format, decoded.rows.mapIndexed { index, row ->
                val account = row.account ?: return@mapIndexed ReviewedImportRow(row,
                    if (row.unsupported) ImportStatus.UNSUPPORTED else ImportStatus.INVALID, row.problem)
                val identity = keys[index]!!
                val prior = saved[identity]
                val members = groups.getValue(identity)
                val previous = metadata[identity]
                val merged = previous?.details?.mergedWith(row.details)
                when {
                    prior != null && account.type == OtpType.HOTP && prior.counter != account.counter -> {
                        ReviewedImportRow(row, ImportStatus.DUPLICATE,
                            "HOTP counter mismatch. Vault: ${prior.counter}; incoming: ${account.counter}. Skipped. Check the counter before switching devices.")
                    }
                    previous != null && merged != previous.details -> ReviewedImportRow(row, ImportStatus.DUPLICATE,
                        if (merged == null) "Notes or tags differ and cannot fit. Keep your original file."
                        else "New notes or tags available. Merging keeps your current information.",
                        mergeId = previous.id.takeIf { merged != null && members.first() == index })
                    identity in saved -> ReviewedImportRow(row, ImportStatus.DUPLICATE, "Already in your vault")
                    identity in conflicts ->
                        ReviewedImportRow(row, ImportStatus.REVIEW, "HOTP counter mismatch. Counter: ${account.counter}. Choose one entry or skip this group.", members.first())
                    members.first() != index -> ReviewedImportRow(row, ImportStatus.DUPLICATE, "Repeated in this export")
                    row.requiresReview -> ReviewedImportRow(row, ImportStatus.REVIEW, row.warning, index)
                    aliases.getValue(identity.alias()).size > 1 ->
                        ReviewedImportRow(row, ImportStatus.REVIEW, "Possible duplicate: matching setup key with a different label. Check before importing.", index)
                    else -> ReviewedImportRow(row, ImportStatus.READY, row.warning)
                }
            }, part = decoded.part)
        }
    }
}
