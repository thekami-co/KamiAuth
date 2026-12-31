package com.auth.thekami.ui.otplist

/** A stable, non-secret label even when the provisioning URI has no issuer. */
internal fun accountLabel(issuer: String?, name: String?, showNames: Boolean, fallback: String,
                          distinguish: Boolean = false): String {
    val service = issuer?.trim()?.takeIf { it.isNotEmpty() }
    if (service == null) return name?.takeIf { showNames && it.isNotBlank() } ?: fallback
    return if (!showNames && distinguish) "$fallback · $service" else service
}

internal fun repeatedIssuers(issuers: List<String?>): Set<String> = issuers.filterNotNull()
    .groupingBy { it.trim().lowercase() }.eachCount().filterValues { it > 1 }.keys
