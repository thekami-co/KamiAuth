package com.auth.thekami.settings

import tech.thekami.kamiauth.storage.domain.model.OtpAccount

// Names are persisted in DataStore. Automatic modes are views over the saved custom order.
enum class AccountSort { MANUAL, RECENT, FREQUENT, ISSUER, ISSUER_DESC, ACCOUNT, NEWEST, OLDEST }

internal fun List<OtpAccount>.orderedBy(mode: AccountSort): List<OtpAccount> {
    fun service(account: OtpAccount) = with(account.otpAuthUri) {
        issuer?.trim()?.takeIf { it.isNotEmpty() } ?: accountName.trim()
    }
    val byService = compareBy<OtpAccount, String>(String.CASE_INSENSITIVE_ORDER, ::service)
    val byName = compareBy<OtpAccount, String>(String.CASE_INSENSITIVE_ORDER) { it.otpAuthUri.accountName.trim() }
    return when (mode) {
        AccountSort.MANUAL -> this
        AccountSort.RECENT -> sortedByDescending { it.lastUsedAt }
        AccountSort.FREQUENT -> sortedWith(compareByDescending<OtpAccount> { it.usageCount }.thenByDescending { it.lastUsedAt })
        AccountSort.ISSUER -> sortedWith(byService.then(byName))
        AccountSort.ISSUER_DESC -> sortedWith(byService.reversed().then(byName))
        AccountSort.ACCOUNT -> sortedWith(byName.then(byService))
        AccountSort.NEWEST -> sortedByDescending { it.createdAt }
        AccountSort.OLDEST -> sortedBy { it.createdAt }
    }
}
