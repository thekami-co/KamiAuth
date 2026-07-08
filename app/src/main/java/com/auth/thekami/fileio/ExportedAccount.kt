package com.auth.thekami.fileio

import kotlinx.serialization.Serializable

/**
 * JSON export shape, deliberately similar to Ente Auth's export format so
 * files exported here (and vice versa) are recognizable and portable
 * between authenticator apps that support plain otpauth-style JSON.
 */
@Serializable
data class ExportedAccount(
    val issuer: String? = null,
    val accountName: String,
    val secret: String,
    val type: String,
    val algorithm: String,
    val digits: Int,
    val period: Long,
    val counter: Long
)

@Serializable
data class ExportedAccountsFile(
    val version: Int = 1,
    val exportedBy: String = "KamiAuth",
    val accounts: List<ExportedAccount>
)
