package com.auth.thekami.ui.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.auth.thekami.settings.LocalModeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import tech.thekami.kamiauth.auth.domain.usecase.ObserveAuthStateUseCase
import javax.inject.Inject

sealed interface AuthStartState {
    data object Loading : AuthStartState
    data object SignedIn : AuthStartState
    data object LocalOnly : AuthStartState
    data object SignedOut : AuthStartState
}

@HiltViewModel
class AuthStateViewModel @Inject constructor(
    observeAuthStateUseCase: ObserveAuthStateUseCase,
    private val localModeRepository: LocalModeRepository
) : ViewModel() {

    val startState: StateFlow<AuthStartState> = combine(
        observeAuthStateUseCase(),
        localModeRepository.enabled
    ) { user, localOnly ->
        when {
            user != null -> AuthStartState.SignedIn
            localOnly -> AuthStartState.LocalOnly
            else -> AuthStartState.SignedOut
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AuthStartState.Loading
    )

    fun enterLocalMode() = localModeRepository.setEnabled(true)
}
