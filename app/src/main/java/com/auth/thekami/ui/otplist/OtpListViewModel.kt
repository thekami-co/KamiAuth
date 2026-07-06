package com.auth.thekami.ui.otplist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import tech.thekami.kamiauth.otp.OtpAuthUriBuilder
import tech.thekami.kamiauth.otp.OtpCodeGenerator
import tech.thekami.kamiauth.otp.OtpResult
import tech.thekami.kamiauth.otp.OtpType
import tech.thekami.kamiauth.storage.domain.model.OtpAccount
import tech.thekami.kamiauth.storage.domain.usecase.DeleteOtpAccountUseCase
import tech.thekami.kamiauth.storage.domain.usecase.IncrementHotpCounterUseCase
import tech.thekami.kamiauth.storage.domain.usecase.ObserveOtpAccountsUseCase
import tech.thekami.kamiauth.storage.domain.usecase.TogglePinOtpAccountUseCase
import javax.inject.Inject

data class OtpListItem(
    val id: String,
    val issuer: String?,
    val accountName: String,
    val code: String,
    val secondsRemaining: Int?,
    val period: Long?,
    val type: OtpType,
    val pinned: Boolean,
    val otpAuthUriString: String
)

@HiltViewModel
class OtpListViewModel @Inject constructor(
    observeOtpAccountsUseCase: ObserveOtpAccountsUseCase,
    private val deleteOtpAccountUseCase: DeleteOtpAccountUseCase,
    private val togglePinOtpAccountUseCase: TogglePinOtpAccountUseCase,
    private val incrementHotpCounterUseCase: IncrementHotpCounterUseCase,
    private val otpCodeGenerator: OtpCodeGenerator,
    private val otpAuthUriBuilder: OtpAuthUriBuilder
) : ViewModel() {

    private val accounts: StateFlow<List<OtpAccount>> = observeOtpAccountsUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Ticks every second so TOTP codes and countdown rings stay live without polling. */
    private val ticker: Flow<Unit> = flow {
        while (true) {
            emit(Unit)
            delay(1_000)
        }
    }

    val items: StateFlow<List<OtpListItem>> = combine(accounts, ticker) { accountList, _ ->
        accountList.mapNotNull { it.toListItem() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private fun OtpAccount.toListItem(): OtpListItem? {
        val result = otpCodeGenerator.generate(otpAuthUri)
        if (result is OtpResult.Failure) return null
        val code = (result as OtpResult.Success).value
        return OtpListItem(
            id = id,
            issuer = otpAuthUri.issuer,
            accountName = otpAuthUri.accountName,
            code = code.value,
            secondsRemaining = code.secondsRemaining,
            period = code.period,
            type = otpAuthUri.type,
            pinned = pinned,
            otpAuthUriString = otpAuthUriBuilder.build(otpAuthUri)
        )
    }

    fun deleteAccount(id: String) {
        viewModelScope.launch { deleteOtpAccountUseCase(id) }
    }

    fun togglePin(id: String, pinned: Boolean) {
        viewModelScope.launch { togglePinOtpAccountUseCase(id, pinned) }
    }

    fun generateNextHotpCode(id: String) {
        val account = accounts.value.firstOrNull { it.id == id } ?: return
        viewModelScope.launch { incrementHotpCounterUseCase(account) }
    }
}
