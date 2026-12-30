package com.auth.thekami.ui.otplist

/** A stable, non-secret label even when the provisioning URI has no issuer. */
internal fun accountLabel(issuer: String?, name: String?, showNames: Boolean, fallback: String): String =
    issuer?.trim()?.takeIf { it.isNotEmpty() }
        ?: name?.takeIf { showNames && it.isNotBlank() }
        ?: fallback
