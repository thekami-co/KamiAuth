package com.auth.thekami.fileio

import kotlinx.serialization.Serializable

/** Versioned KamiAuth transfer schema, also used inside encrypted backups. */
@Serializable
data class ExportedAccount(
    val issuer: String? = null,
    val accountName: String,
    val secret: String,
    val type: String,
    val algorithm: String,
    val digits: Int,
    val period: Long,
    val counter: Long,
    val notes: String = "",
    val tags: List<String> = emptyList()
)

@Serializable
data class ExportedAccountsFile(
    val version: Int = 1,
    val exportedBy: String = "KamiAuth",
    val accounts: List<ExportedAccount>,
    val backupPart: Int? = null,
    val backupParts: Int? = null
)
