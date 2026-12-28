package com.auth.thekami.ui.addaccount

import androidx.compose.runtime.*
import androidx.lifecycle.ViewModel
import tech.thekami.kamiauth.otp.OtpAlgorithm
import tech.thekami.kamiauth.otp.OtpAuthUri
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.model.AccountDetails

/** Scoped to the navigation entry. No setup data in saved state or on disk. */
internal class AccountDraft : ViewModel() {
    var prefill by mutableStateOf<OtpAuthUri?>(null)
    var fields: Fields? = null

    fun discard() {
        fields = null
        prefill = null
    }

    class Fields(initial: OtpAuthUri?, details: AccountDetails) {
        var issuer by mutableStateOf(initial?.issuer.orEmpty())
        var accountName by mutableStateOf(initial?.accountName.orEmpty())
        var secret by mutableStateOf(initial?.secret.orEmpty())
        var type by mutableStateOf(initial?.type ?: OtpType.TOTP)
        var algorithm by mutableStateOf(initial?.algorithm ?: OtpAlgorithm.SHA1)
        var digits by mutableIntStateOf(initial?.digits ?: 6)
        var period by mutableStateOf(initial?.period?.toString() ?: "30")
        var counterDraft by mutableStateOf<String?>(null)
        var notes by mutableStateOf(details.notes)
        var logoDomain by mutableStateOf(details.logoDomain)
        var tags by mutableStateOf(details.tags.joinToString(", "))
        var advanced by mutableStateOf(false)
    }
}
